package br.edu.utfpr.sqs.credito;

import br.edu.utfpr.sqs.common.ConsumidorFila;
import br.edu.utfpr.sqs.common.FilaUtils;
import br.edu.utfpr.sqs.common.JsonUtils;
import br.edu.utfpr.sqs.common.Pedido;
import br.edu.utfpr.sqs.common.SqsClientFactory;
import br.edu.utfpr.sqs.common.SqsConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.Message;
import software.amazon.awssdk.services.sqs.model.MessageAttributeValue;
import software.amazon.awssdk.services.sqs.model.SendMessageRequest;
import software.amazon.awssdk.services.sqs.model.SendMessageResponse;

import java.util.Map;


public class AnalisadorCreditoApp extends ConsumidorFila {

    private static final Logger LOG = LoggerFactory.getLogger(AnalisadorCreditoApp.class);

    private final String urlFilaAprovados;

    public AnalisadorCreditoApp(SqsClient sqs, String urlFilaNovos, String urlFilaAprovados) {
        super(sqs, urlFilaNovos);
        this.urlFilaAprovados = urlFilaAprovados;
    }

    @Override
    protected void processar(Message mensagem) throws Exception {
        Pedido pedido = JsonUtils.deJson(mensagem.body()); // JSON inválido -> exceção -> não apaga
        LOG.info("Analisando crédito do pedido {} ({} x {}, valor {})",
                pedido.getCodigo(), pedido.getQuantidade(), pedido.getProduto(), pedido.getValor());

        if (!Pedido.STATUS_CRIADO.equals(pedido.getStatus())) {
            throw new IllegalStateException("status inesperado '" + pedido.getStatus() + "' (esperado CRIADO)");
        }

        pedido.setStatus(Pedido.STATUS_APROVADO);
        String json = JsonUtils.paraJson(pedido);
        LOG.debug("Payload atualizado: {}", json);

        
        SendMessageResponse resp = sqs.sendMessage(SendMessageRequest.builder()
                .queueUrl(urlFilaAprovados)
                .messageBody(json)
                .messageAttributes(Map.of("codigoPedido", MessageAttributeValue.builder()
                        .dataType("String").stringValue(pedido.getCodigo()).build()))
                .build());

        LOG.info("Pedido {} APROVADO e enviado para '{}' (MessageId: {})",
                pedido.getCodigo(), SqsConfig.FILA_PEDIDOS_APROVADOS, resp.messageId());
        
    }

    public static void main(String[] args) {
        LOG.info("=== App 2: Analisador de Crédito ===");
        try (SqsClient sqs = SqsClientFactory.criar()) {
            String urlNovos = FilaUtils.obterUrl(sqs, SqsConfig.FILA_PEDIDOS_NOVOS);
            String urlAprovados = FilaUtils.obterUrl(sqs, SqsConfig.FILA_PEDIDOS_APROVADOS);

            AnalisadorCreditoApp app = new AnalisadorCreditoApp(sqs, urlNovos, urlAprovados);
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                LOG.info("Encerrando o Analisador de Crédito...");
                app.parar();
            }));
            app.executar();
        } catch (SdkException e) {
            LOG.error("Erro de comunicação com o SQS: {}", e.getMessage());
            LOG.debug("Detalhes", e);
            System.exit(1);
        }
    }
}
