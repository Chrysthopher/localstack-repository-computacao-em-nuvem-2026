package br.edu.utfpr.sqs.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.DeleteMessageRequest;
import software.amazon.awssdk.services.sqs.model.Message;
import software.amazon.awssdk.services.sqs.model.MessageSystemAttributeName;
import software.amazon.awssdk.services.sqs.model.ReceiveMessageRequest;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;


public abstract class ConsumidorFila {

    private final Logger log = LoggerFactory.getLogger(getClass());
    private final AtomicBoolean rodando = new AtomicBoolean(true);

    protected final SqsClient sqs;
    protected final String urlFilaOrigem;

    protected ConsumidorFila(SqsClient sqs, String urlFilaOrigem) {
        this.sqs = sqs;
        this.urlFilaOrigem = urlFilaOrigem;
    }

   
    protected abstract void processar(Message mensagem) throws Exception;

    public void parar() {
        rodando.set(false);
    }

    public void executar() {
        log.info("Aguardando mensagens em {} (Long Polling de {} s)...", urlFilaOrigem, SqsConfig.LONG_POLLING_SEGUNDOS);

        ReceiveMessageRequest receber = ReceiveMessageRequest.builder()
                .queueUrl(urlFilaOrigem)
                .maxNumberOfMessages(SqsConfig.MAX_MENSAGENS)
                .waitTimeSeconds(SqsConfig.LONG_POLLING_SEGUNDOS)
                .messageSystemAttributeNames(MessageSystemAttributeName.APPROXIMATE_RECEIVE_COUNT)
                .build();

        while (rodando.get()) {
            List<Message> mensagens;
            try {
                mensagens = sqs.receiveMessage(receber).messages();
            } catch (SdkException e) {
                if (!rodando.get()) {
                    break;
                }
                log.error("Erro ao receber mensagens da fila: {}. Nova tentativa em 5 s", e.getMessage());
                log.debug("Detalhes do erro", e);
                dormir(5000);
                continue;
            }

            if (mensagens.isEmpty()) {
                log.debug("Long Polling terminou sem mensagens. Aguardando novamente...");
                continue;
            }

            log.debug("{} mensagem(ns) recebida(s)", mensagens.size());
            for (Message mensagem : mensagens) {
                tratar(mensagem);
            }
        }
        log.info("Consumidor finalizado.");
    }

    private void tratar(Message mensagem) {
        String recebimentos = mensagem.attributes().get(MessageSystemAttributeName.APPROXIMATE_RECEIVE_COUNT);
        log.debug("Mensagem {} recebida (tentativa nº {}): {}", mensagem.messageId(), recebimentos, mensagem.body());
        if (recebimentos != null && Integer.parseInt(recebimentos) > 1) {
            log.warn("Mensagem {} está sendo reprocessada (tentativa nº {})", mensagem.messageId(), recebimentos);
        }
        try {
            processar(mensagem);
        } catch (Exception e) {
            log.error("Falha ao processar a mensagem {}. Ela NÃO será apagada e voltará para a fila após o "
                    + "Visibility Timeout. Motivo: {}", mensagem.messageId(), e.getMessage());
            log.debug("Detalhes da falha", e);
            return;
        }
        apagar(mensagem);
    }

    private void apagar(Message mensagem) {
        try {
            sqs.deleteMessage(DeleteMessageRequest.builder()
                    .queueUrl(urlFilaOrigem)
                    .receiptHandle(mensagem.receiptHandle())
                    .build());
            log.debug("Mensagem {} apagada da fila de origem", mensagem.messageId());
        } catch (SdkException e) {
            log.error("Mensagem {} processada, mas não foi possível apagá-la: {}. Ela poderá ser entregue de novo.",
                    mensagem.messageId(), e.getMessage());
        }
    }

    private static void dormir(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
