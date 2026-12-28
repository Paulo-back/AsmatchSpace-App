package br.fmu.projetoasthmaspace.Data.Repository;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;

import androidx.annotation.RequiresApi;
import androidx.core.content.FileProvider;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;

/**
 * Do Android 10 em diante, grava em Downloads. Antes dele isso exigiria pedir permissão,
 * então o arquivo fica na pasta do próprio app.
 */
public class ArquivosPdfAndroid implements ArquivosPdf {

    private static final String PDF = "application/pdf";

    private final Context app;

    public ArquivosPdfAndroid(Context context) {
        this.app = context.getApplicationContext();
    }

    @Override
    public Salvo salvar(String nome, byte[] conteudo) throws IOException {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                ? emDownloads(nome, conteudo) : naPastaDoApp(nome, conteudo);
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private Salvo emDownloads(String nome, byte[] conteudo) throws IOException {
        ContentResolver resolver = app.getContentResolver();
        ContentValues dados = new ContentValues();
        dados.put(MediaStore.Downloads.DISPLAY_NAME, nome);
        dados.put(MediaStore.Downloads.MIME_TYPE, PDF);
        dados.put(MediaStore.Downloads.IS_PENDING, 1);
        Uri uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, dados);
        if (uri == null) throw new IOException("Downloads indisponível");

        try (OutputStream saida = resolver.openOutputStream(uri)) {
            if (saida == null) throw new IOException("Downloads indisponível");
            saida.write(conteudo);
        } catch (IOException e) {
            resolver.delete(uri, null, null); // não deixa um arquivo pela metade
            throw e;
        }
        dados.clear();
        dados.put(MediaStore.Downloads.IS_PENDING, 0);
        resolver.update(uri, dados, null, null);
        return new Salvo(uri.toString(), "PDF salvo em Downloads");
    }

    private Salvo naPastaDoApp(String nome, byte[] conteudo) throws IOException {
        File pasta = app.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
        if (pasta == null) throw new IOException("Armazenamento indisponível");
        File arquivo = new File(pasta, nome);
        try (FileOutputStream saida = new FileOutputStream(arquivo)) {
            saida.write(conteudo);
        }
        Uri uri = FileProvider.getUriForFile(app, app.getPackageName() + ".fileprovider", arquivo);
        return new Salvo(uri.toString(), "PDF salvo na pasta do aplicativo");
    }
}
