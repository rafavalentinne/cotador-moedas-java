package com.cotador.cotacaomoedas;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.text.NumberFormat;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

@JsonIgnoreProperties(ignoreUnknown = true)
record Cotacao(String code, Double bid, String name) {}

@Controller
public class CotacaoController {

    @GetMapping("/")
    public String index(Model model) {
        carregarDados(model);
        return "index";
    }

    @GetMapping("/calcular")
    public String calcularSemDados() { return "redirect:/"; }

    @PostMapping("/calcular")
    public String calcular(@RequestParam("origem") String origem,
                           @RequestParam("destino") String destino,
                           @RequestParam("valor") String valorTexto,
                           Model model) {

        JsonNode raiz = carregarDados(model);

        try {
            Double valor = converterParaDouble(valorTexto);

            double taxaOrigem = getTaxaEmReais(origem, raiz);
            double taxaDestino = getTaxaEmReais(destino, raiz);

            double valorEmReais = valor * taxaOrigem;
            double resultadoFinal = valorEmReais / taxaDestino;

            NumberFormat formatoMoeda = NumberFormat.getNumberInstance(new Locale("pt", "BR"));

            if (destino.equals("BTC")) {
                formatoMoeda.setMinimumFractionDigits(2);
                formatoMoeda.setMaximumFractionDigits(8);
            } else {
                formatoMoeda.setMinimumFractionDigits(2);
                formatoMoeda.setMaximumFractionDigits(2);
            }

            String textoResultado = getSimbolo(destino) + " " + formatoMoeda.format(resultadoFinal);

            model.addAttribute("resultadoConversao", textoResultado);
            model.addAttribute("valorOriginal", valorTexto);
            model.addAttribute("moedaOrigem", origem);
            model.addAttribute("moedaDestino", destino);

        } catch (Exception e) {
            model.addAttribute("erro", "Erro: " + e.getMessage());
        }

        return "index";
    }

    private Double converterParaDouble(String valorTexto) {
        if (valorTexto == null || valorTexto.isEmpty()) return 0.0;
        String limpo = valorTexto.replace(".", "").replace(",", ".");
        return Double.parseDouble(limpo);
    }

    private double getTaxaEmReais(String moeda, JsonNode raiz) {
        if (moeda.equals("BRL")) return 1.0;
        if (moeda.equals("USD")) return raiz.get("USDBRL").get("bid").asDouble();
        if (moeda.equals("EUR")) return raiz.get("EURBRL").get("bid").asDouble();
        if (moeda.equals("BTC")) return raiz.get("BTCBRL").get("bid").asDouble();
        return 1.0;
    }

    private String getSimbolo(String moeda) {
        return switch (moeda) {
            case "USD" -> "US$";
            case "EUR" -> "€";
            case "BTC" -> "₿";
            default -> "R$";
        };
    }

    private JsonNode carregarDados(Model model) {
        try {
            String url = "https://economia.awesomeapi.com.br/last/USD-BRL,EUR-BRL,BTC-BRL";
            HttpClient client = HttpClient.newHttpClient();
            HttpRequest request = HttpRequest.newBuilder().uri(URI.create(url)).GET().build();
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            ObjectMapper mapper = new ObjectMapper();
            JsonNode raiz = mapper.readTree(response.body());

            Cotacao dolar = mapper.treeToValue(raiz.get("USDBRL"), Cotacao.class);
            Cotacao euro = mapper.treeToValue(raiz.get("EURBRL"), Cotacao.class);
            Cotacao btc = mapper.treeToValue(raiz.get("BTCBRL"), Cotacao.class);

            model.addAttribute("dolar", dolar);
            model.addAttribute("euro", euro);
            model.addAttribute("btc", btc);
            model.addAttribute("dataHora", LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM HH:mm")));
            return raiz;
        } catch (Exception e) { return null; }
    }
}