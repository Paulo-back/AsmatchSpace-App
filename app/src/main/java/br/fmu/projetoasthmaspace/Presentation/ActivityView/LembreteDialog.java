package br.fmu.projetoasthmaspace.Presentation.ActivityView;

import android.app.DatePickerDialog;
import android.content.Context;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;

import java.util.Calendar;
import java.util.function.Consumer;

import br.fmu.projetoasthmaspace.Core.Domain.Lembretes.LembreteTemplate;
import br.fmu.projetoasthmaspace.Core.Domain.Lembretes.LembreteTemplateRequest;
import br.fmu.projetoasthmaspace.Core.Util.DataLembrete;
import br.fmu.projetoasthmaspace.Core.Util.LembreteAgendado;
import br.fmu.projetoasthmaspace.R;

/** Janela de criar e editar lembrete. */
final class LembreteDialog {

    private LembreteDialog() {
    }

    /**
     * @param existente o lembrete a editar, ou null para criar um
     * @param aoSalvar  recebe os dados já conferidos
     */
    static void abrir(Context context, @Nullable LembreteTemplate existente,
                      Consumer<LembreteTemplateRequest> aoSalvar) {
        final boolean isEditing = existente != null;

        final int[] horaSelecionada   = {Calendar.getInstance().get(Calendar.HOUR_OF_DAY)};
        final int[] minutoSelecionado = {Calendar.getInstance().get(Calendar.MINUTE)};
        final String[] dataSelecionada    = {isEditing ? existente.dataInicio : DataLembrete.hoje(System.currentTimeMillis())};
        final String[] dataFimSelecionada = {isEditing ? existente.dataFim : null};
        final String[] tipoRecorrencia    = {"NENHUMA"};
        final String[] diasSemana         = {null};

        View dialogView = LayoutInflater.from(context)
                .inflate(R.layout.dialog_novo_lembrete, null);

        EditText     tituloInput      = dialogView.findViewById(R.id.edit_text_titulo_lembrete);
        TextView     textHorario      = dialogView.findViewById(R.id.text_horario_selecionado);
        TextView     textData         = dialogView.findViewById(R.id.text_data_selecionada);
        TextView     textDataFim      = dialogView.findViewById(R.id.text_data_fim_selecionada);
        LinearLayout btnHorario       = dialogView.findViewById(R.id.btn_selecionar_horario);
        LinearLayout btnData          = dialogView.findViewById(R.id.btn_selecionar_data);
        LinearLayout btnDataFim       = dialogView.findViewById(R.id.btn_selecionar_data_fim);
        RadioGroup   radioRecorrencia = dialogView.findViewById(R.id.radio_recorrencia);
        View         cardDiasSemana   = dialogView.findViewById(R.id.card_dias_semana);
        TextView     btnRemoverFim    = dialogView.findViewById(R.id.btn_remover_data_fim);
        View         cardDataFim      = dialogView.findViewById(R.id.card_data_fim);
        View         labelDataFim     = dialogView.findViewById(R.id.label_data_fim);

        CheckBox cbSeg = dialogView.findViewById(R.id.cb_seg);
        CheckBox cbTer = dialogView.findViewById(R.id.cb_ter);
        CheckBox cbQua = dialogView.findViewById(R.id.cb_qua);
        CheckBox cbQui = dialogView.findViewById(R.id.cb_qui);
        CheckBox cbSex = dialogView.findViewById(R.id.cb_sex);
        CheckBox cbSab = dialogView.findViewById(R.id.cb_sab);
        CheckBox cbDom = dialogView.findViewById(R.id.cb_dom);

        if (isEditing) {
            tituloInput.setText(existente.titulo);
            String h = existente.horario;
            if (h != null && h.contains(":")) {
                String[] p = h.split(":");
                horaSelecionada[0]   = Integer.parseInt(p[0]);
                minutoSelecionado[0] = Integer.parseInt(p[1].substring(0, 2));
            }
            textHorario.setText(String.format("%02d:%02d", horaSelecionada[0], minutoSelecionado[0]));
            textHorario.setTextColor(Color.WHITE);
            textData.setText(DataLembrete.porExtenso(dataSelecionada[0]));
            textData.setTextColor(Color.WHITE);
        }

        radioRecorrencia.setOnCheckedChangeListener((group, checkedId) -> {
            if (checkedId == R.id.radio_nenhuma) {
                tipoRecorrencia[0] = "NENHUMA";
                cardDiasSemana.setVisibility(View.GONE);
                cardDataFim.setVisibility(View.GONE);
                labelDataFim.setVisibility(View.GONE);
            } else if (checkedId == R.id.radio_diaria) {
                tipoRecorrencia[0] = "DIARIA";
                cardDiasSemana.setVisibility(View.GONE);
                cardDataFim.setVisibility(View.VISIBLE);
                labelDataFim.setVisibility(View.VISIBLE);
            } else if (checkedId == R.id.radio_semanal) {
                tipoRecorrencia[0] = "SEMANAL";
                cardDiasSemana.setVisibility(View.VISIBLE);
                cardDataFim.setVisibility(View.VISIBLE);
                labelDataFim.setVisibility(View.VISIBLE);
            }
        });

        Runnable mostrarDataFim = () -> {
            boolean temFim = dataFimSelecionada[0] != null;
            textDataFim.setText(temFim ? DataLembrete.porExtenso(dataFimSelecionada[0])
                    : "Sem data de encerramento");
            textDataFim.setTextColor(temFim ? Color.WHITE
                    : ContextCompat.getColor(context, R.color.label_color));
            btnRemoverFim.setVisibility(temFim ? View.VISIBLE : View.GONE);
        };
        btnRemoverFim.setOnClickListener(v -> {
            dataFimSelecionada[0] = null;
            mostrarDataFim.run();
        });

        if (isEditing) {
            // Depois do listener, para que os cartões de dias e data final apareçam
            if ("DIARIA".equals(existente.tipoRecorrencia)) {
                radioRecorrencia.check(R.id.radio_diaria);
            } else if ("SEMANAL".equals(existente.tipoRecorrencia)) {
                radioRecorrencia.check(R.id.radio_semanal);
                String dias = existente.diasSemana == null ? "" : existente.diasSemana;
                CheckBox[] caixas = {cbSeg, cbTer, cbQua, cbQui, cbSex, cbSab, cbDom};
                for (int i = 0; i < caixas.length; i++) {
                    caixas[i].setChecked(dias.contains(String.valueOf(i + 1)));
                }
            }
            mostrarDataFim.run();
        }

        btnHorario.setOnClickListener(v ->
                new android.app.TimePickerDialog(context,
                        (view, hora, minuto) -> {
                            horaSelecionada[0]   = hora;
                            minutoSelecionado[0] = minuto;
                            textHorario.setText(String.format("%02d:%02d", hora, minuto));
                            textHorario.setTextColor(Color.WHITE);
                        },
                        horaSelecionada[0], minutoSelecionado[0], true).show());

        btnData.setOnClickListener(v -> escolherData(context, dataSelecionada[0], data -> {
            dataSelecionada[0] = data;
            textData.setText(DataLembrete.porExtenso(data));
            textData.setTextColor(Color.WHITE);
        }));

        btnDataFim.setOnClickListener(v ->
                escolherData(context, DataLembrete.hoje(System.currentTimeMillis()), data -> {
                    dataFimSelecionada[0] = data;
                    mostrarDataFim.run();
                }));

        AlertDialog dialog = new AlertDialog.Builder(context, R.style.DialogTheme)
                .setTitle(isEditing ? "Editar Lembrete" : "Novo Lembrete")
                .setView(dialogView)
                .setPositiveButton("Salvar", null)
                .setNegativeButton("Cancelar", (d, id) -> d.dismiss())
                .create();

        dialog.setOnShowListener(d -> {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(Color.parseColor("#4FC3F7"));
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setTextColor(Color.parseColor("#8EADD4"));

            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                String titulo = tituloInput.getText().toString().trim();
                if (titulo.isEmpty()) {
                    Toast.makeText(context, "Informe o título.", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (textHorario.getTextColors().getDefaultColor() ==
                        context.getResources().getColor(R.color.label_color, null)) {
                    Toast.makeText(context, "Selecione o horário.", Toast.LENGTH_SHORT).show();
                    return;
                }
                if ("SEMANAL".equals(tipoRecorrencia[0])) {
                    StringBuilder sb = new StringBuilder();
                    if (cbSeg.isChecked()) sb.append("1,");
                    if (cbTer.isChecked()) sb.append("2,");
                    if (cbQua.isChecked()) sb.append("3,");
                    if (cbQui.isChecked()) sb.append("4,");
                    if (cbSex.isChecked()) sb.append("5,");
                    if (cbSab.isChecked()) sb.append("6,");
                    if (cbDom.isChecked()) sb.append("7,");
                    if (sb.length() == 0) {
                        Toast.makeText(context, "Selecione ao menos um dia.", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    diasSemana[0] = sb.toString().replaceAll(",$", "");
                }

                if ("NENHUMA".equals(tipoRecorrencia[0])) dataFimSelecionada[0] = null;

                // Um lembrete antigo com datas erradas ainda pode ter o título ou o horário editado
                boolean mesmasDatas = isEditing && dataSelecionada[0].equals(existente.dataInicio)
                        && dataFimSelecionada[0] != null && dataFimSelecionada[0].equals(existente.dataFim);
                if (!mesmasDatas && LembreteAgendado.terminaAntesDeComecar(dataSelecionada[0], dataFimSelecionada[0])) {
                    Toast.makeText(context, "A data final não pode ser antes do início.",
                            Toast.LENGTH_LONG).show();
                    return;
                }

                String horarioFormatado = String.format("%02d:%02d:00",
                        horaSelecionada[0], minutoSelecionado[0]);

                LembreteTemplateRequest req = new LembreteTemplateRequest(
                        titulo, horarioFormatado, dataSelecionada[0],
                        dataFimSelecionada[0], tipoRecorrencia[0], diasSemana[0]);

                if (isEditing && existente.dataFim != null && req.dataFim == null) req.removerDataFim = true;
                aoSalvar.accept(req);
                dialog.dismiss();
            });
        });

        dialog.show();
    }

    private static void escolherData(Context context, String inicial, Consumer<String> aoEscolher) {
        int[] d = DataLembrete.partes(inicial);
        new DatePickerDialog(context,
                (view, ano, mes, dia) -> aoEscolher.accept(DataLembrete.de(ano, mes, dia)),
                d[0], d[1], d[2]).show();
    }
}
