package br.fmu.projetoasthmaspace.Presentation.Fragment;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import br.fmu.projetoasthmaspace.R;

/** Janela de nova anotação. Só fecha quando o servidor confirmar, para não perder o texto. */
final class NovoSintomaDialog {

    interface AoSalvar {
        void salvar(long momento, String titulo, String intensidade, String descricao);
    }

    private final AlertDialog dialog;
    /** Horário da primeira tentativa: ao repetir, o servidor reconhece o mesmo registro. */
    private Long momento;

    NovoSintomaDialog(Context context, AoSalvar aoSalvar) {
        View tela = LayoutInflater.from(context).inflate(R.layout.dialog_novo_sintoma, null);
        EditText titulo    = tela.findViewById(R.id.edit_text_titulo_sintoma);
        EditText descricao = tela.findViewById(R.id.edit_text_descricao_sintoma);

        dialog = new AlertDialog.Builder(context)
                .setView(tela)
                .setPositiveButton("Salvar", null)
                .setNegativeButton("Cancelar", null)
                .create();
        // Um toque fora da janela não descarta o que foi digitado
        dialog.setCanceledOnTouchOutside(false);
        dialog.show();

        // Definido aqui, e não no Builder, para o toque não fechar a janela
        botaoSalvar().setOnClickListener(v -> {
            String textoTitulo    = titulo.getText().toString().trim();
            String textoDescricao = descricao.getText().toString().trim();
            String intensidade    = intensidadeEscolhida(tela);
            if (textoTitulo.isEmpty() || textoDescricao.isEmpty() || intensidade == null) {
                Toast.makeText(context, "Preencha todos os campos e escolha a intensidade",
                        Toast.LENGTH_SHORT).show();
                return;
            }
            if (momento == null) momento = System.currentTimeMillis();
            aoSalvar.salvar(momento, textoTitulo, intensidade, textoDescricao);
        });
    }

    void mostrarEnvio(boolean enviando) {
        botaoSalvar().setEnabled(!enviando);
        botaoSalvar().setText(enviando ? "Salvando..." : "Salvar");
    }

    /** A confirmação pode ser de uma janela anterior, aberta antes de o celular girar. */
    boolean enviou() {
        return momento != null;
    }

    void fechar() {
        dialog.dismiss();
    }

    private Button botaoSalvar() {
        return dialog.getButton(AlertDialog.BUTTON_POSITIVE);
    }

    static String intensidadeEscolhida(View tela) {
        RadioGroup grupo = tela.findViewById(R.id.radio_group_intensidade);
        RadioButton escolhido = grupo.findViewById(grupo.getCheckedRadioButtonId());
        return escolhido != null ? escolhido.getText().toString() : null;
    }
}
