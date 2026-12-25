package br.fmu.projetoasthmaspace.Presentation.ViewModel;

import java.util.EnumMap;
import java.util.Map;

/** Tudo o que a tela de Informações Pessoais precisa para se desenhar. */
public final class EstadoInformacoesPessoais {

    public final boolean carregando;
    /** Não há dados para mostrar: a pessoa pode tentar de novo. */
    public final boolean falhou;
    public final boolean salvando;
    public final String email;
    /** Depois de gravado, o CPF não muda mais. */
    public final boolean cpfTravado;
    /** O texto de cada campo, já com o que a pessoa digitou. */
    public final Map<CampoPerfil, String> campos;

    EstadoInformacoesPessoais(boolean carregando, boolean falhou, boolean salvando, String email,
                              boolean cpfTravado, Map<CampoPerfil, String> campos) {
        this.carregando = carregando;
        this.falhou = falhou;
        this.salvando = salvando;
        this.email = email;
        this.cpfTravado = cpfTravado;
        this.campos = new EnumMap<>(campos);
    }
}
