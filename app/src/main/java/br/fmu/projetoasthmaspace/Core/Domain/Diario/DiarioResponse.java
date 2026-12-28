package br.fmu.projetoasthmaspace.Core.Domain.Diario;

public class DiarioResponse {
    public Long id;
    public String data;
    public String horario;
    public String titulo;
    public String intensidade;
    public String descricao;

    public Long getId() { return id; }
    public String getData() { return data; }

    /** Nos registros antigos, o título foi gravado no campo da intensidade. */
    public String getTitulo() { return titulo != null ? titulo : intensidade; }

    /** Null nos registros antigos, que não guardaram a intensidade escolhida. */
    public String getIntensidade() { return titulo != null ? intensidade : null; }

    public String getDescricao() { return descricao; }

    public String getHorario() { return horario; }

    public String getHorarioFormatado() {
        if (horario == null) return "";
        return horario.length() >= 5 ? horario.substring(0, 5) : horario;
    }
}