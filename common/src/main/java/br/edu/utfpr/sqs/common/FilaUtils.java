package br.edu.utfpr.sqs.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.CreateQueueRequest;
import software.amazon.awssdk.services.sqs.model.GetQueueUrlRequest;
import software.amazon.awssdk.services.sqs.model.QueueAttributeName;
import software.amazon.awssdk.services.sqs.model.QueueDoesNotExistException;

import java.util.Map;


public final class FilaUtils {

    private static final Logger LOG = LoggerFactory.getLogger(FilaUtils.class);

    private FilaUtils() {
    }

    
    public static String obterUrl(SqsClient sqs, String nomeFila) {
        try {
            String url = sqs.getQueueUrl(GetQueueUrlRequest.builder().queueName(nomeFila).build()).queueUrl();
            LOG.debug("Fila '{}' encontrada: {}", nomeFila, url);
            return url;
        } catch (QueueDoesNotExistException e) {
            if (!SqsConfig.CRIAR_FILAS) {
                LOG.error("A fila '{}' não existe. Crie-a (veja scripts/criar-filas.sh) ou use SQS_CREATE_QUEUES=true", nomeFila);
                throw e;
            }
            LOG.warn("A fila '{}' não existe. Criando automaticamente...", nomeFila);
            String url = sqs.createQueue(CreateQueueRequest.builder()
                    .queueName(nomeFila)
                    .attributes(Map.of(
                            QueueAttributeName.RECEIVE_MESSAGE_WAIT_TIME_SECONDS, "20",
                            QueueAttributeName.VISIBILITY_TIMEOUT, "30"))
                    .build()).queueUrl();
            LOG.info("Fila '{}' criada: {}", nomeFila, url);
            return url;
        }
    }
}
