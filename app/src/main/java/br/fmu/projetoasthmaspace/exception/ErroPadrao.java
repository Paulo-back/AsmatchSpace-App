package br.fmu.projetoasthmaspace.exception;

import com.google.gson.Gson;

import retrofit2.Response;

public class ErroPadrao {
    public String timestamp;
    public int status;
    public String erro;
    public String mensagem;
    public String path;

    /** O motivo enviado pelo servidor, ou o texto padrão se ele não mandar um. */
    public static String mensagem(Response<?> response, String padrao) {
        try {
            ErroPadrao erro = new Gson().fromJson(response.errorBody().string(), ErroPadrao.class);
            if (erro.mensagem != null && !erro.mensagem.isEmpty()) return erro.mensagem;
        } catch (Exception ignored) {
            // Resposta sem corpo ou fora do formato esperado
        }
        return padrao;
    }
}
