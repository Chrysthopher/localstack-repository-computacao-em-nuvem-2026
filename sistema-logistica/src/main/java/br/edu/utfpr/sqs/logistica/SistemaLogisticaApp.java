package br.edu.utfpr.sqs.logistica;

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

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;


public class SistemaLogisticaApp extends ConsumidorFila {

    private static final Logger LOG = LoggerFactory.getLogger(SistemaLogisticaApp.class);

    
    private final Set<String> despachados = ConcurrentHashMap.newKeySet();

    public SistemaLogisticaApp(SqsClient sqs, String urlFilaAprovados) {
        super(sqs, urlFilaAprovados);
    }

    @Override
    protected void processar(Message mensagem) throws Exception {
        Pedido pedido = JsonUtils.deJson(mensagem.body());

        if (!Pedido.STATUS_APROVADO.equals(pedido.getStatus())) {
            throw new IllegalStateException("status inesperado '" + pedido.getStatus() + "' (esperado APROVADO)");
        }

        if (!despachados.add(pedido.getCodigo())) {
            LOG.warn("Pedido {} já foi despachado anteriormente. Mensagem duplicada será apenas removida.",
                    pedido.getCodigo());
            return;
        }

        LOG.info("SAÍDA REGISTRADA: pedido {} | produto: {} | quantidade: {} | valor: {} | status: {} -> pronto para envio",
                pedido.getCodigo(), pedido.getProduto(), pedido.getQuantidade(), pedido.getValor(), pedido.getStatus());
        
    }

    public static void main(String[] args) {
        LOG.info("=== App 3: Sistema de Logística ===");
        try (SqsClient sqs = SqsClientFactory.criar()) {
            String urlAprovados = FilaUtils.obterUrl(sqs, SqsConfig.FILA_PEDIDOS_APROVADOS);

            SistemaLogisticaApp app = new SistemaLogisticaApp(sqs, urlAprovados);
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                LOG.info("Encerrando o Sistema de Logística...");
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
