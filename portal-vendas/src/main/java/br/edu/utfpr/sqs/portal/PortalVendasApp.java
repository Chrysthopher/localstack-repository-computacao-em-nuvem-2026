package br.edu.utfpr.sqs.portal;

import br.edu.utfpr.sqs.common.FilaUtils;
import br.edu.utfpr.sqs.common.JsonUtils;
import br.edu.utfpr.sqs.common.Pedido;
import br.edu.utfpr.sqs.common.SqsClientFactory;
import br.edu.utfpr.sqs.common.SqsConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.MessageAttributeValue;
import software.amazon.awssdk.services.sqs.model.SendMessageRequest;
import software.amazon.awssdk.services.sqs.model.SendMessageResponse;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Scanner;


public class PortalVendasApp {

    private static final Logger LOG = LoggerFactory.getLogger(PortalVendasApp.class);

    public static void main(String[] args) {
        LOG.info("=== App 1: Portal de Vendas ===");
        try (SqsClient sqs = SqsClientFactory.criar();
             Scanner scanner = new Scanner(System.in)) {

            String urlFila = FilaUtils.obterUrl(sqs, SqsConfig.FILA_PEDIDOS_NOVOS);

            boolean continuar = true;
            while (continuar) {
                Pedido pedido = lerPedido(scanner);
                if (pedido == null) {
                    break; 
                }
                enviar(sqs, urlFila, pedido);
                String resposta = lerLinha(scanner, "Registrar outra compra? (s/n): ");
                continuar = resposta != null && resposta.trim().toLowerCase().startsWith("s");
            }
        } catch (SdkException e) {
            LOG.error("Erro de comunicação com o SQS: {}", e.getMessage());
            LOG.debug("Detalhes", e);
            System.exit(1);
        }
        LOG.info("Portal de Vendas encerrado.");
    }

    private static void enviar(SqsClient sqs, String urlFila, Pedido pedido) {
        String json = JsonUtils.paraJson(pedido);
        LOG.debug("Payload gerado: {}", json);
        try {
            SendMessageResponse resp = sqs.sendMessage(SendMessageRequest.builder()
                    .queueUrl(urlFila)
                    .messageBody(json)
                    .messageAttributes(Map.of("codigoPedido", MessageAttributeValue.builder()
                            .dataType("String").stringValue(pedido.getCodigo()).build()))
                    .build());
            LOG.info("Pedido {} enviado para '{}' com status {} (MessageId: {})",
                    pedido.getCodigo(), SqsConfig.FILA_PEDIDOS_NOVOS, pedido.getStatus(), resp.messageId());
        } catch (SdkException e) {
            LOG.error("Não foi possível enviar o pedido {}: {}", pedido.getCodigo(), e.getMessage());
            LOG.debug("Detalhes", e);
        }
    }

    
    private static Pedido lerPedido(Scanner scanner) {
        System.out.println();
        System.out.println("---- Nova compra ----");
        String codigo = lerObrigatorio(scanner, "Código do pedido: ");
        if (codigo == null) return null;
        String produto = lerObrigatorio(scanner, "Produto: ");
        if (produto == null) return null;

        Integer quantidade = null;
        while (quantidade == null) {
            String q = lerLinha(scanner, "Quantidade: ");
            if (q == null) return null;
            try {
                int valorQ = Integer.parseInt(q.trim());
                if (valorQ <= 0) throw new NumberFormatException();
                quantidade = valorQ;
            } catch (NumberFormatException e) {
                LOG.warn("Quantidade inválida '{}'. Informe um número inteiro maior que zero.", q);
            }
        }

        BigDecimal valor = null;
        while (valor == null) {
            String v = lerLinha(scanner, "Valor (ex.: 199.90): ");
            if (v == null) return null;
            try {
                BigDecimal bd = new BigDecimal(v.trim().replace(",", "."));
                if (bd.signum() <= 0) throw new NumberFormatException();
                valor = bd;
            } catch (NumberFormatException e) {
                LOG.warn("Valor inválido '{}'. Informe um número maior que zero.", v);
            }
        }
        return new Pedido(codigo.trim(), produto.trim(), quantidade, valor, Pedido.STATUS_CRIADO);
    }

    private static String lerObrigatorio(Scanner scanner, String rotulo) {
        while (true) {
            String s = lerLinha(scanner, rotulo);
            if (s == null) return null;
            if (!s.isBlank()) return s;
            LOG.warn("Campo obrigatório. Tente novamente.");
        }
    }

    private static String lerLinha(Scanner scanner, String rotulo) {
        System.out.print(rotulo);
        System.out.flush();
        return scanner.hasNextLine() ? scanner.nextLine() : null;
    }
}
