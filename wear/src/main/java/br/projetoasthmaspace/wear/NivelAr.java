package br.projetoasthmaspace.wear;

/** Escala da OpenWeather, de 1 a 5, com os mesmos nomes e cores usados no celular. */
public final class NivelAr {

    private NivelAr() {}

    public static String titulo(int aqi) {
        switch (aqi) {
            case 1: return "🟢 Ar bom";
            case 2: return "🟡 Ar razoável";
            case 3: return "🟠 Ar moderado";
            case 4: return "🔴 Ar ruim";
            case 5: return "🟣 Ar muito ruim";
            default: return "🔵 Qualidade do ar";
        }
    }

    public static boolean grave(int aqi) {
        return aqi >= 4;
    }
}
