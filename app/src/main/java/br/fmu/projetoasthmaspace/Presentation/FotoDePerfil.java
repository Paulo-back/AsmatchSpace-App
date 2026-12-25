package br.fmu.projetoasthmaspace.Presentation;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.ThumbnailUtils;
import android.widget.ImageView;

import androidx.core.graphics.drawable.RoundedBitmapDrawable;
import androidx.core.graphics.drawable.RoundedBitmapDrawableFactory;
import androidx.core.widget.ImageViewCompat;

import br.fmu.projetoasthmaspace.Core.Session.UserSessionManager;

/** A foto que a pessoa escolheu, em círculo. */
public final class FotoDePerfil {

    /** Maior do que qualquer lugar em que a foto aparece, em pixels. */
    private static final int TAMANHO_MAXIMO = 512;

    private FotoDePerfil() {
    }

    /** Sem foto guardada, a imagem que já está na tela continua. */
    public static void mostrar(ImageView imagem) {
        String caminho = new UserSessionManager(imagem.getContext()).getFotoPath();
        Bitmap foto = caminho == null ? null : BitmapFactory.decodeFile(caminho);
        if (foto == null) return;

        int lado = Math.min(TAMANHO_MAXIMO, Math.min(foto.getWidth(), foto.getHeight()));
        // Corta pelo centro, sem achatar
        Bitmap quadrada = ThumbnailUtils.extractThumbnail(foto, lado, lado);
        RoundedBitmapDrawable redonda = RoundedBitmapDrawableFactory.create(imagem.getResources(), quadrada);
        redonda.setCircular(true);
        ImageViewCompat.setImageTintList(imagem, null); // a cor é só do ícone padrão
        imagem.setImageDrawable(redonda);
    }
}
