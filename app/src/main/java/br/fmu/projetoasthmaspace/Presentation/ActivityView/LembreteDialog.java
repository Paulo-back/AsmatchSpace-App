package br.fmu.projetoasthmaspace.Presentation.ActivityView;

import android.app.DatePickerDialog;
import android.app.Dialog;
import android.app.TimePickerDialog;
import android.content.Context;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.RadioGroup;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;

import java.util.Calendar;
import java.util.function.Consumer;

import br.fmu.projetoasthmaspace.Core.Util.DataLembrete;
import br.fmu.projetoasthmaspace.Presentation.AoMudarTexto;
import br.fmu.projetoasthmaspace.Presentation.ViewModel.LembretesViewModel;
import br.fmu.projetoasthmaspace.Presentation.ViewModel.RascunhoDeLembrete;
import br.fmu.projetoasthmaspace.R;

/** Janela de criar e editar lembrete. O que é escolhido fica no ViewModel, que diz quando abrir e fechar. */
final class LembreteDialog {

    /** Na ordem dos dias, de segunda a domingo. */
    private static final int[] DIAS = {R.id.cb_seg, R.id.cb_ter, R.id.cb_qua, R.id.cb_qui,
            R.id.cb_sex, R.id.cb_sab, R.id.cb_dom};

    private final Context context;
    private final RascunhoDeLembrete rascunho;
    private final View tela;
    private final AlertDialog dialog;
    /** O relógio ou calendário aberto por cima da janela, ou null. */
    private Dialog seletor;

    LembreteDialog(Context context, LembretesViewModel viewModel) {
        this.context = context;
        rascunho = viewModel.rascunho();
        tela = LayoutInflater.from(context).inflate(R.layout.dialog_novo_lembrete, null);
        preencher();
        ouvir();

        dialog = new AlertDialog.Builder(context, R.style.DialogTheme)
                .setTitle(rascunho.editando() ? "Editar Lembrete" : "Novo Lembrete")
                .setView(tela)
                .setPositiveButton("Salvar", null)
                .setNegativeButton("Cancelar", (d, w) -> viewModel.descartar())
                .setOnCancelListener(d -> viewModel.descartar())
                .create();
        // Um toque fora da janela não descarta o que foi digitado
        dialog.setCanceledOnTouchOutside(false);
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setTextColor(Color.parseColor("#8EADD4"));
        // Definido aqui, e não no Builder, para o toque não fechar a janela
        botaoSalvar().setOnClickListener(v -> viewModel.salvar());
    }

    void mostrarEnvio(boolean enviando) {
        botaoSalvar().setEnabled(!enviando);
        botaoSalvar().setText(enviando ? "Salvando..." : "Salvar");
        botaoSalvar().setTextColor(Color.parseColor(enviando ? "#8EADD4" : "#4FC3F7"));
    }

    /** Só tira da tela; o rascunho continua no ViewModel. */
    void fechar() {
        if (seletor != null) seletor.dismiss();
        dialog.dismiss();
    }

    private Button botaoSalvar() {
        return dialog.getButton(AlertDialog.BUTTON_POSITIVE);
    }

    // ── Campos ──

    private void preencher() {
        tela.<EditText>findViewById(R.id.edit_text_titulo_lembrete).setText(rascunho.titulo);
        RadioGroup recorrencia = tela.findViewById(R.id.radio_recorrencia);
        recorrencia.check(rascunho.recorrencia.equals(RascunhoDeLembrete.DIARIA) ? R.id.radio_diaria
                : rascunho.recorrencia.equals(RascunhoDeLembrete.SEMANAL) ? R.id.radio_semanal
                : R.id.radio_nenhuma);
        for (int i = 0; i < DIAS.length; i++) {
            tela.<CheckBox>findViewById(DIAS[i]).setChecked(rascunho.dias.contains(i + 1));
        }
        mostrarEscolhas();
    }

    private void ouvir() {
        AoMudarTexto.em(tela.findViewById(R.id.edit_text_titulo_lembrete), texto -> rascunho.titulo = texto);
        tela.<RadioGroup>findViewById(R.id.radio_recorrencia).setOnCheckedChangeListener((grupo, id) -> {
            rascunho.recorrencia = id == R.id.radio_diaria ? RascunhoDeLembrete.DIARIA
                    : id == R.id.radio_semanal ? RascunhoDeLembrete.SEMANAL : RascunhoDeLembrete.NENHUMA;
            mostrarEscolhas();
        });
        for (int i = 0; i < DIAS.length; i++) {
            int dia = i + 1;
            tela.<CheckBox>findViewById(DIAS[i]).setOnCheckedChangeListener((caixa, marcada) -> {
                if (marcada) rascunho.dias.add(dia);
                else rascunho.dias.remove(dia);
            });
        }
        tela.findViewById(R.id.btn_selecionar_horario).setOnClickListener(v -> escolherHorario());
        tela.findViewById(R.id.btn_selecionar_data).setOnClickListener(v ->
                escolherData(rascunho.dataInicio, data -> rascunho.dataInicio = data));
        tela.findViewById(R.id.btn_selecionar_data_fim).setOnClickListener(v ->
                escolherData(null, data -> rascunho.dataFim = data));
        tela.findViewById(R.id.btn_remover_data_fim).setOnClickListener(v -> {
            rascunho.dataFim = null;
            mostrarEscolhas();
        });
    }

    /** O que não é digitado: horário, datas e as partes que dependem da repetição. */
    private void mostrarEscolhas() {
        if (rascunho.horario != null) mostrar(R.id.text_horario_selecionado, rascunho.horario);
        if (rascunho.dataInicio != null) {
            mostrar(R.id.text_data_selecionada, DataLembrete.porExtenso(rascunho.dataInicio));
        }

        boolean temFim = rascunho.dataFim != null;
        TextView fim = tela.findViewById(R.id.text_data_fim_selecionada);
        fim.setText(temFim ? DataLembrete.porExtenso(rascunho.dataFim) : "Sem data de encerramento");
        fim.setTextColor(temFim ? Color.WHITE : ContextCompat.getColor(context, R.color.label_color));
        aparecer(R.id.btn_remover_data_fim, temFim);

        boolean repete = !rascunho.recorrencia.equals(RascunhoDeLembrete.NENHUMA);
        aparecer(R.id.card_dias_semana, rascunho.recorrencia.equals(RascunhoDeLembrete.SEMANAL));
        aparecer(R.id.card_data_fim, repete);
        aparecer(R.id.label_data_fim, repete);
    }

    private void mostrar(int campo, String texto) {
        TextView view = tela.findViewById(campo);
        view.setText(texto);
        view.setTextColor(Color.WHITE);
    }

    private void aparecer(int parte, boolean sim) {
        tela.findViewById(parte).setVisibility(sim ? View.VISIBLE : View.GONE);
    }

    // ── Relógio e calendário ──

    private void escolherHorario() {
        Calendar agora = Calendar.getInstance();
        int hora = agora.get(Calendar.HOUR_OF_DAY);
        int minuto = agora.get(Calendar.MINUTE);
        if (rascunho.horario != null) {
            String[] p = rascunho.horario.split(":");
            hora = Integer.parseInt(p[0]);
            minuto = Integer.parseInt(p[1]);
        }
        seletor = new TimePickerDialog(context, (view, h, m) -> {
            rascunho.horario = RascunhoDeLembrete.horario(h, m);
            mostrarEscolhas();
        }, hora, minuto, true);
        seletor.show();
    }

    /** @param inicial a data em que o calendário abre, ou null para hoje */
    private void escolherData(String inicial, Consumer<String> aoEscolher) {
        int[] d = DataLembrete.partes(inicial != null ? inicial : DataLembrete.hoje(System.currentTimeMillis()));
        seletor = new DatePickerDialog(context, (view, ano, mes, dia) -> {
            aoEscolher.accept(DataLembrete.de(ano, mes, dia));
            mostrarEscolhas();
        }, d[0], d[1], d[2]);
        seletor.show();
    }
}
