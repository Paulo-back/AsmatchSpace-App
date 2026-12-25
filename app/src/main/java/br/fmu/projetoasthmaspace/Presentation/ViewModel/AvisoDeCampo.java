package br.fmu.projetoasthmaspace.Presentation.ViewModel;

/** Leva a pessoa até um campo, com o erro a corrigir ou null se for só o próximo a preencher. */
public final class AvisoDeCampo {

    public final CampoPerfil campo;
    public final String erro;

    AvisoDeCampo(CampoPerfil campo, String erro) {
        this.campo = campo;
        this.erro = erro;
    }
}
