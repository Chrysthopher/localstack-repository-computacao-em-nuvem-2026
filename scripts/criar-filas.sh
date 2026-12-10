#!/bin/bash

set -e

AWS_CMD=${AWS_CMD:-aws}
if [ -n "$1" ]; then
  AWS_CMD="$AWS_CMD --endpoint-url $1"
fi

criar_fila() { # nome
  local nome=$1
  local dlq_url dlq_arn
  dlq_url=$($AWS_CMD sqs create-queue --queue-name "${nome}-dlq" --query QueueUrl --output text)
  dlq_arn=$($AWS_CMD sqs get-queue-attributes --queue-url "$dlq_url" \
            --attribute-names QueueArn --query Attributes.QueueArn --output text)
  $AWS_CMD sqs create-queue --queue-name "$nome" --attributes \
    "{\"ReceiveMessageWaitTimeSeconds\":\"20\",\"VisibilityTimeout\":\"30\",\"RedrivePolicy\":\"{\\\"deadLetterTargetArn\\\":\\\"${dlq_arn}\\\",\\\"maxReceiveCount\\\":\\\"5\\\"}\"}" \
    --query QueueUrl --output text
}

criar_fila pedidos-novos
criar_fila pedidos-aprovados
echo "Filas existentes:"
$AWS_CMD sqs list-queues --output text
