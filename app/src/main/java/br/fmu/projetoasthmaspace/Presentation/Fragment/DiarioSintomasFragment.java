package br.fmu.projetoasthmaspace.Presentation.Fragment;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.facebook.shimmer.ShimmerFrameLayout;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import br.fmu.projetoasthmaspace.Core.Domain.Diario.DiarioParser;
import br.fmu.projetoasthmaspace.Core.Domain.Diario.DiarioResponse;
import br.fmu.projetoasthmaspace.Data.Repository.ArquivosPdf;
import br.fmu.projetoasthmaspace.Presentation.ViewModel.DiarioViewModel;
import br.fmu.projetoasthmaspace.Presentation.ViewModel.EdicaoDeAnotacao;
import br.fmu.projetoasthmaspace.Presentation.ViewModel.EstadoDiario;
import br.fmu.projetoasthmaspace.R;
import br.fmu.projetoasthmaspace.databinding.FragmentDiarioSintomasBinding;

/** Só desenha o estado do {@link DiarioViewModel} e repassa os toques para ele. */
public class DiarioSintomasFragment extends Fragment {

    private static final String[] PERIODOS = {
            "Último mês", "Últimos 2 meses", "Últimos 3 meses",
            "Últimos 6 meses", "Últimos 9 meses", "Último ano"
    };
    private static final int[] MESES = {1, 2, 3, 6, 9, 12};

    private FragmentDiarioSintomasBinding binding;
    private DiarioViewModel viewModel;
    private NovoSintomaDialog novoSintoma;
    /** Se os campos de edição já estão na tela: redesenhar apagaria o que a pessoa digitou. */
    private boolean camposNaTela = false;

    private ShimmerFrameLayout shimmerLayout;
    private boolean skeletonInflado = false;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentDiarioSintomasBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this, new DiarioViewModel.Fabrica(requireContext()))
                .get(DiarioViewModel.class);

        configurarPeriodo();
        binding.btnBaixarPdf.setOnClickListener(v -> viewModel.baixarPdf());
        binding.fabAdicionarSintoma.setOnClickListener(v -> abrirNovoSintoma());
        binding.fabEditarSintoma.setOnClickListener(v -> {
            if (camposNaTela) salvarEdicao();
            else viewModel.editar();
        });

        viewModel.estado().observe(getViewLifecycleOwner(), this::desenhar);
        viewModel.mensagem().observe(getViewLifecycleOwner(), texto -> {
            if (texto == null) return;
            avisar(texto);
            viewModel.mensagemMostrada();
        });
        viewModel.registrado().observe(getViewLifecycleOwner(), sim -> {
            if (sim == null) return;
            if (novoSintoma != null && novoSintoma.enviou()) fecharNovoSintoma();
            binding.scrollDiario.scrollTo(0, 0);
            viewModel.registroVisto();
        });
        viewModel.pdf().observe(getViewLifecycleOwner(), salvo -> {
            if (salvo == null) return;
            viewModel.pdfAberto();
            abrirPdf(salvo);
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        if (!isHidden()) viewModel.carregar();
    }

    @Override
    public void onHiddenChanged(boolean hidden) {
        super.onHiddenChanged(hidden);
        if (!hidden && viewModel != null) viewModel.carregar();
    }

    private void configurarPeriodo() {
        ArrayAdapter<String> adapter = new ArrayAdapter<String>(
                requireContext(), android.R.layout.simple_spinner_item, PERIODOS) {
            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                View v = super.getView(position, convertView, parent);
                ((TextView) v.findViewById(android.R.id.text1))
                        .setTextColor(getResources().getColor(R.color.white, null));
                return v;
            }
            @Override
            public View getDropDownView(int position, View convertView, ViewGroup parent) {
                View v = super.getDropDownView(position, convertView, parent);
                TextView tv = v.findViewById(android.R.id.text1);
                tv.setTextColor(getResources().getColor(R.color.white, null));
                tv.setBackgroundColor(android.graphics.Color.parseColor("#162040"));
                tv.setPadding(32, 24, 32, 24);
                return v;
            }
        };

        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        binding.spinnerPeriodo.setAdapter(adapter);
        // Quem lembra o período é o ViewModel: o Spinner restaurado sozinho podia mostrar outro
        binding.spinnerPeriodo.setSaveEnabled(false);
        int periodo = viewModel.estado().getValue().periodo;
        for (int i = 0; i < MESES.length; i++) {
            if (MESES[i] == periodo) binding.spinnerPeriodo.setSelection(i);
        }
        binding.spinnerPeriodo.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                viewModel.trocarPeriodo(MESES[position]);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
    }

    // ── Desenho ───────────────────────────────────────────────────────────────

    private void desenhar(EstadoDiario estado) {
        binding.textDataAtual.setText(DiarioParser.exibirData(estado.dia, "dd 'de' MMMM"));
        desenharHoje(estado);
        exibirDatasAnteriores(estado.anteriores);

        binding.fabEditarSintoma.setImageResource(estado.editando ? R.drawable.ic_save : R.drawable.ic_edit);
        binding.fabEditarSintoma.setEnabled(!estado.salvandoEdicao);
        binding.fabAdicionarSintoma.setVisibility(estado.editando ? View.GONE : View.VISIBLE);
        binding.btnBaixarPdf.setEnabled(!estado.baixandoPdf);
        binding.btnBaixarPdf.setText(estado.baixandoPdf ? "Baixando..." : "PDF");
        if (novoSintoma != null) novoSintoma.mostrarEnvio(estado.registrando);

        if (estado.carregando) mostrarSkeleton();
        else esconderSkeleton();
    }

    private void desenharHoje(EstadoDiario estado) {
        if (estado.editando && camposNaTela) {
            tirarExcluidas(estado.hoje);
            return;
        }
        exibirAnotacoes(binding.containerAnotacoesHoje, estado.hoje, estado.editando);
        // As anotações de hoje ficam no topo
        if (estado.editando) binding.scrollDiario.scrollTo(0, 0);
        camposNaTela = estado.editando;
    }

    /** Tira só as excluídas, para não perder a edição das outras. */
    private void tirarExcluidas(List<DiarioResponse> hoje) {
        Set<Long> ids = new HashSet<>();
        for (DiarioResponse r : hoje) ids.add(r.getId());
        LinearLayout campos = binding.containerAnotacoesHoje;
        for (int i = campos.getChildCount() - 1; i >= 0; i--) {
            if (!ids.contains((Long) campos.getChildAt(i).getTag())) campos.removeViewAt(i);
        }
    }

    private void exibirAnotacoes(LinearLayout container,
                                 List<DiarioResponse> lista,
                                 boolean editMode) {
        container.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(getContext());

        for (final DiarioResponse resp : lista) {
            final View itemView = inflater.inflate(
                    editMode ? R.layout.item_anotacao_diario_edit : R.layout.item_anotacao_diario,
                    container, false);
            if (editMode) {
                EditText editTitulo    = itemView.findViewById(R.id.edit_titulo_sintoma);
                EditText editDescricao = itemView.findViewById(R.id.edit_descricao_sintoma);
                editTitulo.setText(resp.getTitulo());
                marcarIntensidade(itemView, resp.getIntensidade());
                editDescricao.setText(resp.getDescricao());
                itemView.findViewById(R.id.btn_excluir_anotacao)
                        .setOnClickListener(v -> confirmarExclusao(resp.getId()));
            } else {
                TextView itemHorario     = itemView.findViewById(R.id.item_horario);
                TextView itemTitulo      = itemView.findViewById(R.id.item_titulo);
                TextView itemIntensidade = itemView.findViewById(R.id.item_intensidade);
                TextView itemDescricao   = itemView.findViewById(R.id.item_descricao);

                itemHorario.setText(resp.getHorarioFormatado());
                itemTitulo.setText(resp.getTitulo());
                itemIntensidade.setText("Intensidade: " + resp.getIntensidade());
                itemIntensidade.setVisibility(resp.getIntensidade() != null ? View.VISIBLE : View.GONE);
                itemDescricao.setText(resp.getDescricao() != null ? resp.getDescricao() : "");

                itemView.setOnClickListener(v -> {
                    String intensidade = resp.getIntensidade() != null
                            ? "Intensidade: " + resp.getIntensidade() + "\n" : "";
                    String descricaoFormatada = (resp.getDescricao() != null && !resp.getDescricao().isEmpty())
                            ? resp.getDescricao() : "(Nenhuma descrição fornecida)";
                    new AlertDialog.Builder(getContext())
                            .setTitle(resp.getTitulo())
                            .setMessage(intensidade + "Anotado às: " + resp.getHorarioFormatado() + "\n\n" + descricaoFormatada)
                            .setPositiveButton("Fechar", null)
                            .show();
                });
            }
            itemView.setTag(resp.getId());
            container.addView(itemView);
        }
    }

    private void exibirDatasAnteriores(Map<String, List<DiarioResponse>> map) {
        binding.containerAnotacoesAnteriores.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(getContext());

        for (Map.Entry<String, List<DiarioResponse>> entry : map.entrySet()) {
            final String dataString = entry.getKey();
            final List<DiarioResponse> lista = entry.getValue();

            View item = inflater.inflate(R.layout.item_data_anterior,
                    binding.containerAnotacoesAnteriores, false);
            TextView textData = item.findViewById(R.id.text_data_anterior_item);
            textData.setText(DiarioParser.exibirData(dataString, "dd 'de' MMMM 'de' yyyy"));
            item.setOnClickListener(v -> showDialogAnteriores(dataString, lista));
            binding.containerAnotacoesAnteriores.addView(item);
        }
    }

    private void showDialogAnteriores(String data, List<DiarioResponse> lista) {
        View dialogView = getLayoutInflater()
                .inflate(R.layout.dialog_anotacoes_anteriores, null);

        TextView dialogTitle = dialogView.findViewById(R.id.dialog_data_anterior_titulo);
        dialogTitle.setText("Anotações de " + DiarioParser.exibirData(data, "dd/MM/yyyy"));

        exibirAnotacoes(
                dialogView.findViewById(R.id.dialog_container_anotacoes_anteriores),
                lista, false);

        AlertDialog alertDialog = new AlertDialog.Builder(getContext())
                .setView(dialogView).create();
        dialogView.findViewById(R.id.dialog_btn_fechar_anterior)
                .setOnClickListener(v -> alertDialog.dismiss());
        alertDialog.show();
    }

    private static void marcarIntensidade(View tela, String intensidade) {
        RadioGroup grupo = tela.findViewById(R.id.radio_group_intensidade);
        for (int i = 0; i < grupo.getChildCount(); i++) {
            RadioButton opcao = (RadioButton) grupo.getChildAt(i);
            if (opcao.getText().toString().equals(intensidade)) grupo.check(opcao.getId());
        }
    }

    private void mostrarSkeleton() {
        if (!skeletonInflado) {
            shimmerLayout = (ShimmerFrameLayout) binding.skeletonStub.inflate();
            skeletonInflado = true;
        }
        shimmerLayout.setVisibility(View.VISIBLE);
        shimmerLayout.startShimmer();
        binding.scrollDiario.setVisibility(View.GONE);
    }

    private void esconderSkeleton() {
        if (shimmerLayout != null) {
            shimmerLayout.stopShimmer();
            shimmerLayout.setVisibility(View.GONE);
        }
        binding.scrollDiario.setVisibility(View.VISIBLE);
    }

    // ── Ações ─────────────────────────────────────────────────────────────────

    private void abrirNovoSintoma() {
        novoSintoma = new NovoSintomaDialog(requireContext(), viewModel::registrar);
        novoSintoma.mostrarEnvio(viewModel.estado().getValue().registrando);
    }

    private void fecharNovoSintoma() {
        if (novoSintoma != null) novoSintoma.fechar();
        novoSintoma = null;
    }

    private void salvarEdicao() {
        List<EdicaoDeAnotacao> anotacoes = new ArrayList<>();
        for (int i = 0; i < binding.containerAnotacoesHoje.getChildCount(); i++) {
            View item = binding.containerAnotacoesHoje.getChildAt(i);
            anotacoes.add(new EdicaoDeAnotacao((Long) item.getTag(),
                    texto(item, R.id.edit_titulo_sintoma),
                    NovoSintomaDialog.intensidadeEscolhida(item),
                    texto(item, R.id.edit_descricao_sintoma)));
        }
        Long incompleta = viewModel.salvarEdicao(anotacoes);
        if (incompleta == null) return;

        View item = binding.containerAnotacoesHoje.findViewWithTag(incompleta);
        EditText vazio = item.findViewById(texto(item, R.id.edit_titulo_sintoma).isEmpty()
                ? R.id.edit_titulo_sintoma : R.id.edit_descricao_sintoma);
        vazio.setError("Preencha este campo");
    }

    private static String texto(View item, int campo) {
        return ((EditText) item.findViewById(campo)).getText().toString().trim();
    }

    private void confirmarExclusao(long id) {
        new AlertDialog.Builder(requireContext())
                .setTitle("Excluir Anotação")
                .setMessage("Tem certeza que deseja excluir esta anotação?")
                .setPositiveButton("Excluir", (dialog, which) -> viewModel.excluir(id))
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private void abrirPdf(ArquivosPdf.Salvo salvo) {
        Intent intent = new Intent(Intent.ACTION_VIEW)
                .setDataAndType(Uri.parse(salvo.uri), "application/pdf")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            startActivity(intent);
            avisar(salvo.aviso);
        } catch (ActivityNotFoundException e) {
            avisar(salvo.aviso + ". Nenhum aplicativo para abrir PDF.");
        }
    }

    private void avisar(String texto) {
        Toast.makeText(getContext(), texto, Toast.LENGTH_LONG).show();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        fecharNovoSintoma();
        viewModel.abandonarEdicao();
        camposNaTela = false;
        skeletonInflado = false; // a próxima view tem outro skeleton
        shimmerLayout = null;
        binding = null;
    }
}
