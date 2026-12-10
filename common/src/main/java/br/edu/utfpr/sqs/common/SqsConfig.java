package br.edu.utfpr.sqs.common;

import java.net.URI;
import java.util.Optional;

public final class SqsConfig {

   
    public static final String FILA_PEDIDOS_NOVOS =
            ler("fila.pedidos.novos", "FILA_PEDIDOS_NOVOS").orElse("pedidos-novos");

    
    public static final String FILA_PEDIDOS_APROVADOS =
            ler("fila.pedidos.aprovados", "FILA_PEDIDOS_APROVADOS").orElse("pedidos-aprovados");

   
    public static final int LONG_POLLING_SEGUNDOS =
            Integer.parseInt(ler("sqs.wait.seconds", "SQS_WAIT_SECONDS").orElse("20"));

   
    public static final int MAX_MENSAGENS =
            Integer.parseInt(ler("sqs.max.messages", "SQS_MAX_MESSAGES").orElse("10"));

   
    public static final boolean CRIAR_FILAS =
            Boolean.parseBoolean(ler("sqs.create.queues", "SQS_CREATE_QUEUES").orElse("true"));

    private SqsConfig() {
    }

    
    public static Optional<URI> endpoint() {
        return ler("sqs.endpoint", "SQS_ENDPOINT_URL").map(URI::create);
    }

    
    public static Optional<String> perfil() {
        return ler("aws.profile", "AWS_PROFILE");
    }

    
    public static Optional<String> regiao() {
        return ler("aws.region", "AWS_REGION");
    }

    static Optional<String> ler(String propriedade, String variavelAmbiente) {
        String valor = System.getProperty(propriedade);
        if (valor == null || valor.isBlank()) {
            valor = System.getenv(variavelAmbiente);
        }
        return (valor == null || valor.isBlank()) ? Optional.empty() : Optional.of(valor.trim());
    }
}
