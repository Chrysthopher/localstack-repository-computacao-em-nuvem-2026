#!/bin/bash
set -e

criar_fila() { # nome
  local nome=$1
  local dlq_url dlq_arn
  dlq_url=$(awslocal sqs create-queue --queue-name "${nome}-dlq" --query QueueUrl --output text)
  dlq_arn=$(awslocal sqs get-queue-attributes --queue-url "$dlq_url" \
            --attribute-names QueueArn --query Attributes.QueueArn --output text)
  awslocal sqs create-queue --queue-name "$nome" --attributes \
    "{\"ReceiveMessageWaitTimeSeconds\":\"20\",\"VisibilityTimeout\":\"30\",\"RedrivePolicy\":\"{\\\"deadLetterTargetArn\\\":\\\"${dlq_arn}\\\",\\\"maxReceiveCount\\\":\\\"5\\\"}\"}"
}

criar_fila pedidos-novos
criar_fila pedidos-aprovados
echo "Filas do projeto criadas."
