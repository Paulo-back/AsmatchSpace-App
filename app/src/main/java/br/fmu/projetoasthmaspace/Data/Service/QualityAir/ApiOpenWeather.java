package br.fmu.projetoasthmaspace.Data.Service.QualityAir;

import br.fmu.projetoasthmaspace.BuildConfig;
import br.fmu.projetoasthmaspace.Data.Service.Client.HttpLogs;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;


public class ApiOpenWeather {

    private static final String BASE_URL =
            "https://api.openweathermap.org/data/2.5/";

    private static final String API_KEY = BuildConfig.API_KEY;

    private static Retrofit retrofit;

    public static ApiServiceOpenWeather getApiService() {

        if (retrofit == null) {

            OkHttpClient client = new OkHttpClient.Builder()
                    // Antes do interceptor da chave, para o appid não aparecer no log
                    .addInterceptor(HttpLogs.criar())
                    .addInterceptor(chain -> {
                        Request original = chain.request();
                        HttpUrl url = original.url().newBuilder()
                                .addQueryParameter("appid", API_KEY)
                                .build();

                        Request request = original.newBuilder()
                                .url(url)
                                .build();

                        // Devolve a resposta com a URL original: o log também mostra a URL da resposta
                        return chain.proceed(request).newBuilder().request(original).build();
                    })
                    .build();

            retrofit = new Retrofit.Builder()
                    .baseUrl(BASE_URL)
                    .addConverterFactory(GsonConverterFactory.create())
                    .client(client)
                    .build();
        }

        return retrofit.create(ApiServiceOpenWeather.class);
    }

}

