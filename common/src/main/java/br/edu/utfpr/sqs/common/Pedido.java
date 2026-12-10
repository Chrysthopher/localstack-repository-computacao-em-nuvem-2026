package br.edu.utfpr.sqs.common;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;


@JsonIgnoreProperties(ignoreUnknown = true)
public class Pedido {

    public static final String STATUS_CRIADO = "CRIADO";
    public static final String STATUS_APROVADO = "APROVADO";

    private String codigo;
    private String produto;
    private int quantidade;
    private BigDecimal valor;
    private String status;

    public Pedido() {
    }

    public Pedido(String codigo, String produto, int quantidade, BigDecimal valor, String status) {
        this.codigo = codigo;
        this.produto = produto;
        this.quantidade = quantidade;
        this.valor = valor;
        this.status = status;
    }

    public String getCodigo() { return codigo; }
    public void setCodigo(String codigo) { this.codigo = codigo; }

    public String getProduto() { return produto; }
    public void setProduto(String produto) { this.produto = produto; }

    public int getQuantidade() { return quantidade; }
    public void setQuantidade(int quantidade) { this.quantidade = quantidade; }

    public BigDecimal getValor() { return valor; }
    public void setValor(BigDecimal valor) { this.valor = valor; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    @Override
    public String toString() {
        return "Pedido{codigo='" + codigo + "', produto='" + produto + "', quantidade=" + quantidade
                + ", valor=" + valor + ", status='" + status + "'}";
    }
}
