package br.fmu.projetoasthmaspace.Data.Service.Client;

import br.fmu.projetoasthmaspace.BuildConfig;
import okhttp3.Interceptor;
import okhttp3.logging.HttpLoggingInterceptor;

/** Log de rede: desligado em release; em debug só método, URL e status, nunca cabeçalhos ou corpo. */
public final class HttpLogs {

    private HttpLogs() {}

    public static Interceptor criar() {
        return new HttpLoggingInterceptor().setLevel(BuildConfig.DEBUG
                ? HttpLoggingInterceptor.Level.BASIC
                : HttpLoggingInterceptor.Level.NONE);
    }
}
