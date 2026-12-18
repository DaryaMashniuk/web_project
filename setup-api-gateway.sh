#!/bin/bash
set -e

echo "=== 1. Создание таблиц DynamoDB и бакета S3 ==="
docker exec floci-cloud-emulator awslocal dynamodb create-table \
    --table-name Users \
    --attribute-definitions AttributeName=username,AttributeType=S \
    --key-schema AttributeName=username,KeyType=HASH \
    --billing-mode PAY_PER_REQUEST >/dev/null 2>&1 || echo "Таблица Users уже существует"

docker exec floci-cloud-emulator awslocal dynamodb create-table \
    --table-name DeviceSessions \
    --attribute-definitions AttributeName=tokenHash,AttributeType=S \
    --key-schema AttributeName=tokenHash,KeyType=HASH \
    --billing-mode PAY_PER_REQUEST >/dev/null 2>&1 || echo "Таблица DeviceSessions уже существует"

docker exec floci-cloud-emulator awslocal s3 mb s3://app-logs-bucket >/dev/null 2>&1 || echo "Бакет S3 уже существует"

echo "=== 2. Создание REST API в AWS API Gateway ==="
API_ID=$(docker exec floci-cloud-emulator awslocal apigateway create-rest-api \
    --name "PhotoGalleryCloudAPI" \
    --query 'id' \
    --output text)

echo "Создан API Gateway с ID: $API_ID"

# Получаем ID корневого ресурса '/'
ROOT_ID=$(docker exec floci-cloud-emulator awslocal apigateway get-resources \
    --rest-api-id "$API_ID" \
    --query 'items[?path==`/`].id' \
    --output text)

echo "Корневой Resource ID: $ROOT_ID"

# Функция для создания ресурса и настройки интеграции с хостом
setup_route() {
    local PATH_PART=$1
    local TARGET_PATH=$2

    echo "Настройка маршрута /$PATH_PART в API Gateway..."
    
    # 1. Создаем ресурс (например, /register)
    RESOURCE_ID=$(docker exec floci-cloud-emulator awslocal apigateway create-resource \
        --rest-api-id "$API_ID" \
        --parent-id "$ROOT_ID" \
        --path-part "$PATH_PART" \
        --query 'id' \
        --output text)

    # 2. Добавляем метод POST
    docker exec floci-cloud-emulator awslocal apigateway put-method \
        --rest-api-id "$API_ID" \
        --resource-id "$RESOURCE_ID" \
        --http-method POST \
        --authorization-type "NONE" >/dev/null

    # 3. Настраиваем проксирование запроса на Spring Boot (порт 8080)
    docker exec floci-cloud-emulator awslocal apigateway put-integration \
        --rest-api-id "$API_ID" \
        --resource-id "$RESOURCE_ID" \
        --http-method POST \
        --type HTTP_PROXY \
        --integration-http-method POST \
        --uri "http://host.docker.internal:8080/api/aws/auth/$TARGET_PATH" >/dev/null
}

# Настраиваем /register и /login
setup_route "register" "register"
setup_route "login" "login"

echo "=== 3. Создание развертывания (Deployment) на стадию 'dev' ==="
docker exec floci-cloud-emulator awslocal apigateway create-deployment \
    --rest-api-id "$API_ID" \
    --stage-name dev >/dev/null

echo "================================================================="
echo "ГОТОВО! AWS API Gateway успешно развернут!"
echo "Маршруты AWS API Gateway готовы к приему запросов:"
echo "Регистрация: POST http://localhost:4566/restapis/$API_ID/dev/_user_request_/register"
echo "Вход:        POST http://localhost:4566/restapis/$API_ID/dev/_user_request_/login"
echo "================================================================="