package br.fmu.projetoasthmaspace;

import static org.junit.Assert.assertFalse;

import java.io.IOException;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import br.fmu.projetoasthmaspace.Data.Service.Client.ApiService;
import br.fmu.projetoasthmaspace.Data.Service.ViaCep.ApiServiceViaCep;
import okhttp3.MediaType;
import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/** Guarda os pedidos feitos ao servidor, para o teste escolher quando e como cada um é respondido. */
class ServidorFalso {

    private static class Pedido {
        String metodo;
        Object[] dados;
        Callback<Object> resposta;
    }

    private final List<Pedido> abertos = new ArrayList<>();

    final ApiService api = (ApiService) Proxy.newProxyInstance(ApiService.class.getClassLoader(),
            new Class<?>[]{ApiService.class}, (p, metodo, dados) -> chamada(metodo.getName(), dados));

    final ApiServiceViaCep viaCep = (ApiServiceViaCep) Proxy.newProxyInstance(ApiServiceViaCep.class.getClassLoader(),
            new Class<?>[]{ApiServiceViaCep.class}, (p, metodo, dados) -> chamada(metodo.getName(), dados));

    @SuppressWarnings("unchecked")
    private Object chamada(String nome, Object[] dados) {
        return Proxy.newProxyInstance(Call.class.getClassLoader(), new Class<?>[]{Call.class}, (p, metodo, args) -> {
            if (!metodo.getName().equals("enqueue")) throw new UnsupportedOperationException(metodo.getName());
            Pedido pedido = new Pedido();
            pedido.metodo = nome;
            pedido.dados = dados;
            pedido.resposta = (Callback<Object>) args[0];
            abertos.add(pedido);
            return null;
        });
    }

    int abertos(String metodo) {
        int n = 0;
        for (Pedido p : abertos) if (p.metodo.equals(metodo)) n++;
        return n;
    }

    /** O primeiro dado enviado no pedido aberto mais antigo. */
    Object dado(String metodo) {
        for (Pedido p : abertos) if (p.metodo.equals(metodo)) return p.dados[0];
        throw new AssertionError("Nenhum pedido aberto: " + metodo);
    }

    /** Todos os dados enviados no pedido aberto mais antigo. */
    Object[] todos(String metodo) {
        for (Pedido p : abertos) if (p.metodo.equals(metodo)) return p.dados;
        throw new AssertionError("Nenhum pedido aberto: " + metodo);
    }

    String dados(String metodo) {
        return Arrays.toString(todos(metodo));
    }

    void responder(String metodo, Object corpo) {
        tirar(metodo, false).onResponse(null, Response.success(corpo));
    }

    /** Responde o pedido mais novo antes dos anteriores. */
    void responderUltimo(String metodo, Object corpo) {
        tirar(metodo, true).onResponse(null, Response.success(corpo));
    }

    void recusar(String metodo, int codigo, String corpo) {
        tirar(metodo, false).onResponse(null,
                Response.error(codigo, ResponseBody.create(corpo, MediaType.get("application/json"))));
    }

    void semRede(String metodo) {
        tirar(metodo, false).onFailure(null, new IOException("sem rede"));
    }

    private Callback<Object> tirar(String metodo, boolean ultimo) {
        Pedido achado = null;
        for (Pedido p : abertos) {
            if (p.metodo.equals(metodo) && (achado == null || ultimo)) achado = p;
        }
        assertFalse("Nenhum pedido aberto: " + metodo, achado == null);
        abertos.remove(achado);
        return achado.resposta;
    }
}
