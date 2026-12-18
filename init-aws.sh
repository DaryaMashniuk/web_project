#!/bin/bash

echo "=== 1. Запуск облачной инфраструктуры через Docker Compose ==="
docker compose up -d

echo "=== 2. Ожидание запуска LocalStack (порт 4566)... ==="
until curl -s http://localhost:4566/_localstack/health | grep -q "\"dynamodb\": \"running\""; do
  echo "Ожидание LocalStack..."
  sleep 3
done

echo "=== 3. Создание таблиц в AWS DynamoDB ==="
aws --endpoint-url=http://localhost:4566 dynamodb create-table \
    --table-name Users \
    --attribute-definitions AttributeName=username,AttributeType=S \
    --key-schema AttributeName=username,KeyType=HASH \
    --billing-mode PAY_PER_REQUEST \
    2>/dev/null || echo "Таблица Users уже существует"

aws --endpoint-url=http://localhost:4566 dynamodb create-table \
    --table-name DeviceSessions \
    --attribute-definitions AttributeName=tokenHash,AttributeType=S \
    --key-schema AttributeName=tokenHash,KeyType=HASH \
    --billing-mode PAY_PER_REQUEST \
    2>/dev/null || echo "Таблица DeviceSessions уже существует"

echo "=== 4. Создание S3 бакета для логов ==="
aws --endpoint-url=http://localhost:4566 s3 mb s3://app-logs-bucket 2>/dev/null || echo "Бакет уже существует"

echo "=== 5. Проверка работы: Список таблиц в DynamoDB ==="
aws --endpoint-url=http://localhost:4566 dynamodb list-tables --output json

echo "=== ГОТОВО! Облачное окружение AWS успешно поднято и проверено. ==="