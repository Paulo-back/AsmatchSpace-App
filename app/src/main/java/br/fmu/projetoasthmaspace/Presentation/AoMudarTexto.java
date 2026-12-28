package br.fmu.projetoasthmaspace.Presentation;

import android.text.Editable;
import android.text.TextWatcher;
import android.widget.EditText;

import java.util.function.Consumer;

/** Avisa a cada mudança no texto de um campo. */
public final class AoMudarTexto implements TextWatcher {

    private final EditText campo;
    private final Consumer<String> avisar;

    private AoMudarTexto(EditText campo, Consumer<String> avisar) {
        this.campo = campo;
        this.avisar = avisar;
    }

    public static void em(EditText campo, Consumer<String> avisar) {
        campo.addTextChangedListener(new AoMudarTexto(campo, avisar));
    }

    @Override
    public void beforeTextChanged(CharSequence s, int inicio, int antes, int depois) {
    }

    @Override
    public void onTextChanged(CharSequence s, int inicio, int antes, int depois) {
    }

    @Override
    public void afterTextChanged(Editable s) {
        // Lido do campo: outra máscara pode ter trocado o texto depois deste aviso
        avisar.accept(campo.getText().toString());
    }
}
