package br.fmu.projetoasthmaspace.Presentation.Fragment;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.RadioButton;
import android.widget.RadioGroup;

import androidx.appcompat.app.AlertDialog;

import br.fmu.projetoasthmaspace.Presentation.AoMudarTexto;
import br.fmu.projetoasthmaspace.Presentation.ViewModel.DiarioViewModel;
import br.fmu.projetoasthmaspace.Presentation.ViewModel.RascunhoDeAnotacao;
import br.fmu.projetoasthmaspace.R;

/** Janela de nova anotação. O que é digitado fica no ViewModel, que diz quando abrir e fechar. */
final class NovoSintomaDialog {

    private final AlertDialog dialog;

    NovoSintomaDialog(Context context, DiarioViewModel viewModel) {
        RascunhoDeAnotacao rascunho = viewModel.novaAnotacao();
        View tela = LayoutInflater.from(context).inflate(R.layout.dialog_novo_sintoma, null);
        EditText titulo    = tela.findViewById(R.id.edit_text_titulo_sintoma);
        EditText descricao = tela.findViewById(R.id.edit_text_descricao_sintoma);
        RadioGroup intensidade = tela.findViewById(R.id.radio_group_intensidade);

        titulo.setText(rascunho.titulo);
        descricao.setText(rascunho.descricao);
        marcarIntensidade(tela, rascunho.intensidade);
        AoMudarTexto.em(titulo, texto -> rascunho.titulo = texto);
        AoMudarTexto.em(descricao, texto -> rascunho.descricao = texto);
        intensidade.setOnCheckedChangeListener((g, id) -> rascunho.intensidade = intensidadeEscolhida(tela));

        dialog = new AlertDialog.Builder(context)
                .setView(tela)
                .setPositiveButton("Salvar", null)
                .setNegativeButton("Cancelar", (d, w) -> viewModel.descartarNova())
                .setOnCancelListener(d -> viewModel.descartarNova())
                .create();
        // Um toque fora da janela não descarta o que foi digitado
        dialog.setCanceledOnTouchOutside(false);
        dialog.show();
        // Definido aqui, e não no Builder, para o toque não fechar a janela
        botaoSalvar().setOnClickListener(v -> viewModel.registrar());
    }

    void mostrarEnvio(boolean enviando) {
        botaoSalvar().setEnabled(!enviando);
        botaoSalvar().setText(enviando ? "Salvando..." : "Salvar");
    }

    /** Só tira da tela; o rascunho continua no ViewModel. */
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

    static void marcarIntensidade(View tela, String intensidade) {
        RadioGroup grupo = tela.findViewById(R.id.radio_group_intensidade);
        for (int i = 0; i < grupo.getChildCount(); i++) {
            RadioButton opcao = (RadioButton) grupo.getChildAt(i);
            if (opcao.getText().toString().equals(intensidade)) grupo.check(opcao.getId());
        }
    }
}
