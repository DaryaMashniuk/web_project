package com.example.photogallery.service;

import com.example.photogallery.dto.LoginRequest;
import com.example.photogallery.dto.RefreshTokenRequest;
import com.example.photogallery.dto.RegisterRequest;
import com.example.photogallery.dto.TokenResponse;
import com.example.photogallery.utils.JwtUtils;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;

import java.time.Instant;
import java.util.*;

@Service
public class AwsAuthService {

    private final DynamoDbClient dynamoDb;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtils jwtUtils;
    private final S3LogService s3LogService;

    @Value("${aws.dynamodb.users-table:Users}")
    private String usersTable;

    @Value("${aws.dynamodb.sessions-table:DeviceSessions}")
    private String sessionsTable;

    public AwsAuthService(DynamoDbClient dynamoDb, PasswordEncoder passwordEncoder, JwtUtils jwtUtils, S3LogService s3LogService) {
        this.dynamoDb = dynamoDb;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtils = jwtUtils;
        this.s3LogService = s3LogService;
    }

    // АВТОМАТИЧЕСКОЕ СОЗДАНИЕ ТАБЛИЦ В DYNAMODB ПРИ СТАРТЕ
    @PostConstruct
    public void initTables() {
        createTableIfNotExists(usersTable, "username");
        createTableIfNotExists(sessionsTable, "tokenHash");
    }

    private void createTableIfNotExists(String tableName, String partitionKey) {
        try {
            dynamoDb.createTable(CreateTableRequest.builder()
                    .tableName(tableName)
                    .keySchema(KeySchemaElement.builder().attributeName(partitionKey).keyType(KeyType.HASH).build())
                    .attributeDefinitions(AttributeDefinition.builder().attributeName(partitionKey).attributeType(ScalarAttributeType.S).build())
                    .billingMode(BillingMode.PAY_PER_REQUEST)
                    .build());
            System.out.println(">>> [AWS DynamoDB] Таблица " + tableName + " успешно создана!");
        } catch (ResourceInUseException e) {
            System.out.println(">>> [AWS DynamoDB] Таблица " + tableName + " уже существует.");
        } catch (Exception e) {
            System.err.println(">>> [AWS DynamoDB] Ошибка при подключении к Floci/LocalStack: " + e.getMessage());
        }
    }

    public void register(RegisterRequest request) {
        initTables(); // Подстраховка, если контейнер поднялся чуть позже приложения

        Map<String, AttributeValue> existing = dynamoDb.getItem(GetItemRequest.builder()
                .tableName(usersTable)
                .key(Map.of("username", AttributeValue.builder().s(request.getUsername()).build()))
                .build()).item();

        if (existing != null && !existing.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Username already exists");
        }

        // Генерируем безопасный положительный Long ID
        String numericId = String.valueOf(Math.abs(UUID.randomUUID().getMostSignificantBits() % 1_000_000_000L));

        Map<String, AttributeValue> item = Map.of(
                "id", AttributeValue.builder().s(numericId).build(),
                "username", AttributeValue.builder().s(request.getUsername()).build(),
                "password", AttributeValue.builder().s(passwordEncoder.encode(request.getPassword())).build()
        );

        dynamoDb.putItem(PutItemRequest.builder().tableName(usersTable).item(item).build());
        s3LogService.uploadLog("REGISTER", "Пользователь зарегистрирован в DynamoDB: " + request.getUsername());
    }

    public TokenResponse login(LoginRequest request) {
        Map<String, AttributeValue> user = dynamoDb.getItem(GetItemRequest.builder()
                .tableName(usersTable)
                .key(Map.of("username", AttributeValue.builder().s(request.getUsername()).build()))
                .build()).item();

        if (user == null || user.isEmpty() || !passwordEncoder.matches(request.getPassword(), user.get("password").s())) {
            s3LogService.uploadLog("LOGIN_FAILED", "Неудачный вход для: " + request.getUsername());
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials");
        }

        s3LogService.uploadLog("LOGIN_SUCCESS", "Успешный вход для: " + request.getUsername());
        return createSessionAndGenerateTokens(user.get("id").s(), request.getUsername(), request.getDeviceId());
    }

    public TokenResponse refreshTokens(RefreshTokenRequest request) {
        String hash = jwtUtils.hashTokenSha256(request.getRefreshToken());

        Map<String, AttributeValue> session = dynamoDb.getItem(GetItemRequest.builder()
                .tableName(sessionsTable)
                .key(Map.of("tokenHash", AttributeValue.builder().s(hash).build()))
                .build()).item();

        if (session == null || session.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid refresh token");
        }

        long expiry = Long.parseLong(session.get("expiry").n());
        if (expiry < Instant.now().toEpochMilli()) {
            dynamoDb.deleteItem(DeleteItemRequest.builder()
                    .tableName(sessionsTable)
                    .key(Map.of("tokenHash", AttributeValue.builder().s(hash).build()))
                    .build());
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Refresh token expired");
        }

        // Удаляем старый использованный токен при ротации (Лаба 4!)
        dynamoDb.deleteItem(DeleteItemRequest.builder()
                .tableName(sessionsTable)
                .key(Map.of("tokenHash", AttributeValue.builder().s(hash).build()))
                .build());

        return createSessionAndGenerateTokens(
                session.get("userId").s(),
                session.get("username").s(),
                session.get("deviceId").s()
        );
    }

    public void logout(String rawRefreshToken) {
        String hash = jwtUtils.hashTokenSha256(rawRefreshToken);
        dynamoDb.deleteItem(DeleteItemRequest.builder()
                .tableName(sessionsTable)
                .key(Map.of("tokenHash", AttributeValue.builder().s(hash).build()))
                .build());
        s3LogService.uploadLog("LOGOUT", "Пользователь вышел из системы");
    }

    private TokenResponse createSessionAndGenerateTokens(String userId, String username, String deviceId) {
        String rawRefreshToken = jwtUtils.generateRawRefreshToken();
        String tokenHash = jwtUtils.hashTokenSha256(rawRefreshToken);
        Instant expiryDate = Instant.now().plusMillis(jwtUtils.getRefreshExpirationMs());
        String sessionId = UUID.randomUUID().toString();

        Map<String, AttributeValue> sessionItem = Map.of(
                "tokenHash", AttributeValue.builder().s(tokenHash).build(),
                "userId", AttributeValue.builder().s(userId).build(),
                "username", AttributeValue.builder().s(username).build(),
                "deviceId", AttributeValue.builder().s(deviceId).build(),
                "sessionId", AttributeValue.builder().s(sessionId).build(),
                "expiry", AttributeValue.builder().n(String.valueOf(expiryDate.toEpochMilli())).build()
        );

        dynamoDb.putItem(PutItemRequest.builder().tableName(sessionsTable).item(sessionItem).build());

        long numericId = 1L;
        try {
            numericId = Long.parseLong(userId);
        } catch (NumberFormatException ignored) {}

        String accessToken = jwtUtils.generateAccessToken(numericId, username, Set.of("ROLE_USER"), deviceId, sessionId);
        return new TokenResponse(accessToken, rawRefreshToken, deviceId);
    }
}