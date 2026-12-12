package lab.app;

import com.sun.net.httpserver.*;
import lab.simulador.Cenario;
import lab.simulador.Laboratorio;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Set;

public final class Servidor {
    private record Erro(String erro) {}

    private static final Map<String, String> ARQUIVOS = Map.of(
        "/", "text/html; charset=utf-8",
        "/style.css", "text/css; charset=utf-8",
        "/app.js", "text/javascript; charset=utf-8",
        "/cenarios.js", "text/javascript; charset=utf-8",
        "/painel.js", "text/javascript; charset=utf-8"
    );

    private final int porta;
    private Laboratorio lab = new Laboratorio();

    private Servidor(int porta) { this.porta = porta; }

    public static void main(String[] args) throws IOException {
        int porta = args.length == 0 ? 8080 : Integer.parseInt(args[0]);
        if (porta < 1 || porta > 65535) throw new IllegalArgumentException("Porta inválida");
        HttpServer http = HttpServer.create(new InetSocketAddress("127.0.0.1", porta), 0);
        http.createContext("/", new Servidor(porta)::atender);
        http.start();
        System.out.println("Laboratório disponível em http://127.0.0.1:" + porta);
    }

    private synchronized void atender(HttpExchange req) throws IOException {
        try (req) {
            String host = req.getRequestHeaders().getFirst("Host");
            if (host == null || !Set.of("127.0.0.1:" + porta, "localhost:" + porta).contains(host)) {
                json(req, 403, new Erro("Abra o laboratório pelo endereço local mostrado no terminal."));
                return;
            }
            String caminho = req.getRequestURI().getRawPath();
            if (caminho.startsWith("/api/")) {
                api(req, caminho);
            } else if (ARQUIVOS.containsKey(caminho) && "GET".equals(req.getRequestMethod())) {
                String nome = caminho.equals("/") ? "/index.html" : caminho;
                try (var recurso = Servidor.class.getResourceAsStream("/web" + nome)) {
                    if (recurso == null) json(req, 404, new Erro("Recurso não encontrado."));
                    else enviar(req, 200, ARQUIVOS.get(caminho), recurso.readAllBytes());
                }
            } else json(req, 404, new Erro("Rota não encontrada."));
        }
    }

    private void api(HttpExchange req, String caminho) throws IOException {
        if (caminho.equals("/api/estado")) {
            if ("GET".equals(req.getRequestMethod())) json(req, 200, lab.estado());
            else metodo(req, "GET");
            return;
        }
        if (!Set.of("/api/criar", "/api/avancar", "/api/reprocessar", "/api/reiniciar").contains(caminho)) {
            json(req, 404, new Erro("Rota não encontrada."));
            return;
        }
        if (!"POST".equals(req.getRequestMethod())) { metodo(req, "POST"); return; }
        if (!"1".equals(req.getRequestHeaders().getFirst("X-Laboratorio"))) {
            json(req, 403, new Erro("Ação deve vir do painel local."));
            return;
        }
        try {
            switch (caminho) {
                case "/api/criar" -> {
                    String query = req.getRequestURI().getRawQuery();
                    if (query == null || !query.startsWith("cenario=")) throw new IllegalArgumentException();
                    lab.criar(Cenario.valueOf(query.substring("cenario=".length())));
                }
                case "/api/avancar" -> lab.avancar();
                case "/api/reprocessar" -> lab.reprocessar();
                case "/api/reiniciar" -> lab = new Laboratorio();
                default -> throw new IllegalStateException("Rota inválida");
            }
            json(req, 200, lab.estado());
        } catch (IllegalArgumentException erro) {
            json(req, 400, new Erro("Cenário inválido."));
        } catch (IllegalStateException erro) {
            json(req, 409, new Erro(erro.getMessage()));
        }
    }

    private static void metodo(HttpExchange req, String permitido) throws IOException {
        req.getResponseHeaders().set("Allow", permitido);
        json(req, 405, new Erro("Método não permitido."));
    }

    private static void json(HttpExchange req, int status, Object objeto) throws IOException {
        enviar(req, status, "application/json; charset=utf-8", Json.escrever(objeto).getBytes(StandardCharsets.UTF_8));
    }

    private static void enviar(HttpExchange req, int status, String tipo, byte[] dados) throws IOException {
        var headers = req.getResponseHeaders();
        headers.set("Content-Type", tipo);
        headers.set("Cache-Control", "no-store");
        headers.set("X-Content-Type-Options", "nosniff");
        headers.set("Content-Security-Policy", "default-src 'self'; object-src 'none'; base-uri 'none'; frame-ancestors 'none'");
        req.sendResponseHeaders(status, dados.length);
        req.getResponseBody().write(dados);
    }
}
