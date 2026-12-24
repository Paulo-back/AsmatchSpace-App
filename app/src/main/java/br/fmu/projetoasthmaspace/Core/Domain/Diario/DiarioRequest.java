package br.fmu.projetoasthmaspace.Core.Domain.Diario;

public class DiarioRequest {
    /** Null ao editar um registro antigo sem escolher a intensidade: ele continua no formato antigo. */
    public String titulo;
    public String intensidade;
    public String descricao;

    public String data;
    public String horario;

    public DiarioRequest(String data, String horario, String titulo, String intensidade, String descricao) {
        this.data = data;
        this.horario = horario;
        this.titulo = titulo;
        this.intensidade = intensidade;
        this.descricao = descricao;
    }

    public DiarioRequest() {}
}

