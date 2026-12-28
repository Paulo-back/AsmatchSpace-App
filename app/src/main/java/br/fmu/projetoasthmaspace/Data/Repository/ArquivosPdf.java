package br.fmu.projetoasthmaspace.Data.Repository;

import java.io.IOException;

/** Onde os PDFs baixados são guardados no aparelho. */
public interface ArquivosPdf {

    Salvo salvar(String nome, byte[] conteudo) throws IOException;

    final class Salvo {
        /** Endereço para outro aplicativo abrir o arquivo. */
        public final String uri;
        /** Onde ficou, já pronto para mostrar à pessoa. */
        public final String aviso;

        public Salvo(String uri, String aviso) {
            this.uri = uri;
            this.aviso = aviso;
        }
    }
}
