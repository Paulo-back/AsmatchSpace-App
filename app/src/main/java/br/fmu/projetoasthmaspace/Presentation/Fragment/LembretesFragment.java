package br.fmu.projetoasthmaspace.Presentation.Fragment;

import android.content.Context;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.facebook.shimmer.ShimmerFrameLayout;

import java.util.List;
import java.util.Locale;
import java.util.Map;

import br.fmu.projetoasthmaspace.Presentation.ActivityView.MainActivity;
import br.fmu.projetoasthmaspace.Core.Domain.Lembretes.LembreteInstancia;
import br.fmu.projetoasthmaspace.Core.Util.DataLembrete;
import br.fmu.projetoasthmaspace.Core.Util.PermissoesLembrete;
import br.fmu.projetoasthmaspace.Presentation.ViewModel.EstadoLembretes;
import br.fmu.projetoasthmaspace.Presentation.ViewModel.EstadoLembretes.Filtro;
import br.fmu.projetoasthmaspace.Presentation.ViewModel.LembretesViewModel;
import br.fmu.projetoasthmaspace.R;
import br.fmu.projetoasthmaspace.databinding.FragmentLembretesBinding;
import br.fmu.projetoasthmaspace.databinding.CardLembreteStatBinding;

/** Só desenha o estado do {@link LembretesViewModel} e repassa os toques para ele. */
public class LembretesFragment extends Fragment {

    private FragmentLembretesBinding binding;
    private LembretesViewModel viewModel;

    private LembreteDialog janela;

    private ShimmerFrameLayout shimmerLayout;
    private boolean skeletonInflado = false;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentLembretesBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this, new LembretesViewModel.Fabrica(requireContext()))
                .get(LembretesViewModel.class);

        binding.btnAtivarPermissao.setOnClickListener(v ->
                ((MainActivity) requireActivity()).ativarPermissoesDeLembrete());
        binding.fabNovoLembrete.setOnClickListener(v -> viewModel.abrirNovo());
        binding.fabEditarLembrete.setOnClickListener(v -> viewModel.alternarEdicao());

        binding.statHoje.getRoot().setOnClickListener(v -> viewModel.filtrar(Filtro.HOJE));
        binding.statProgramados.getRoot().setOnClickListener(v -> viewModel.filtrar(Filtro.PENDENTES));
        binding.statConcluidos.getRoot().setOnClickListener(v -> viewModel.filtrar(Filtro.CONCLUIDOS));
        binding.statTodos.getRoot().setOnClickListener(v -> viewModel.filtrar(Filtro.TODOS));
        binding.btnFiltrarPeriodo.setOnClickListener(v -> escolherPeriodo());

        observar();
    }

    private void observar() {
        viewModel.estado().observe(getViewLifecycleOwner(), this::desenhar);
        viewModel.mensagem().observe(getViewLifecycleOwner(), texto -> {
            if (texto == null) return;
            Toast.makeText(getContext(), texto, Toast.LENGTH_LONG).show();
            viewModel.mensagemMostrada();
        });
    }

    /** Carrega mesmo com a aba escondida: é o que confere os alarmes ao abrir o app. */
    @Override
    public void onResume() {
        super.onResume();
        viewModel.carregar();
        atualizarAvisoDePermissao();
    }

    @Override
    public void onHiddenChanged(boolean hidden) {
        super.onHiddenChanged(hidden);
        if (!hidden && viewModel != null) viewModel.carregar();
    }

    /** Aviso fixo enquanto o aparelho impedir o lembrete de aparecer ou de tocar na hora. */
    private void atualizarAvisoDePermissao() {
        if (binding == null) return;
        Context ctx = requireContext();
        boolean bloqueado = !PermissoesLembrete.notificacaoLiberada(ctx, PermissoesLembrete.CANAL_LEMBRETES);
        boolean impreciso = !PermissoesLembrete.alarmeExatoLiberado(ctx);

        binding.avisoPermissao.setVisibility(bloqueado || impreciso ? View.VISIBLE : View.GONE);
        binding.textoAvisoPermissao.setText(bloqueado
                ? R.string.aviso_notificacao_bloqueada : R.string.aviso_alarme_impreciso);
    }

    // ── Desenho ───────────────────────────────────────────────────────────────

    private void desenhar(EstadoLembretes estado) {
        binding.btnFiltrarPeriodo.setText("Últimos " + estado.periodo + " dias");
        binding.fabEditarLembrete.setText(estado.editando ? "Concluir" : "Editar");
        binding.fabNovoLembrete.setVisibility(estado.editando ? View.GONE : View.VISIBLE);

        if (estado.carregado) {
            desenharResumo(estado);
            desenharLista(estado);
        }
        if (estado.carregando) mostrarSkeleton();
        else esconderSkeleton();
        desenharJanela(estado);
    }

    private void desenharJanela(EstadoLembretes estado) {
        if (!estado.janelaAberta) {
            fecharJanela();
            return;
        }
        if (janela == null) janela = new LembreteDialog(requireContext(), viewModel);
        janela.mostrarEnvio(estado.salvando);
    }

    private void fecharJanela() {
        if (janela != null) janela.fechar();
        janela = null;
    }

    private void desenharResumo(EstadoLembretes estado) {
        setupCard(binding.statHoje,       "Hoje",      estado.hoje,
                R.drawable.icon_hoje,        R.drawable.bg_icon_hoje,        R.color.blue_navy);
        setupCard(binding.statProgramados, "Pendentes", estado.pendentes,
                R.drawable.icon_programados, R.drawable.bg_icon_programados, R.color.red_dark);
        setupCard(binding.statTodos,       "Todos",    estado.todos,
                R.drawable.icon_todos,       R.drawable.bg_icon_todos,       R.color.gray_dark);
        setupCard(binding.statConcluidos,  "Concluídos", estado.concluidos,
                R.drawable.icon_concluidos,  R.drawable.bg_icon_concluidos,  R.color.green_dark);

        destacar(binding.statHoje,        Filtro.HOJE,       estado.filtro);
        destacar(binding.statProgramados, Filtro.PENDENTES,  estado.filtro);
        destacar(binding.statConcluidos,  Filtro.CONCLUIDOS, estado.filtro);
        destacar(binding.statTodos,       Filtro.TODOS,      estado.filtro);
    }

    /** Com um filtro ativo, os outros cartões ficam apagados. */
    private static void destacar(CardLembreteStatBinding cartao, Filtro doCartao, Filtro ativo) {
        cartao.getRoot().setAlpha(ativo == Filtro.TODOS || ativo == doCartao ? 1.0f : 0.5f);
    }

    private void desenharLista(EstadoLembretes estado) {
        binding.containerLembretes.removeAllViews();

        if (estado.dias.isEmpty()) {
            TextView vazio = new TextView(getContext());
            vazio.setText(estado.filtro == Filtro.TODOS
                    ? "Nenhum lembrete encontrado."
                    : "Nenhum lembrete nesta categoria.");
            vazio.setTextColor(Color.parseColor("#8EADD4"));
            vazio.setTextSize(14f);
            vazio.setPadding(0, 24, 0, 0);
            binding.containerLembretes.addView(vazio);
            return;
        }

        LayoutInflater inflater = LayoutInflater.from(getContext());

        for (Map.Entry<String, List<LembreteInstancia>> dia : estado.dias.entrySet()) {
            String data = dia.getKey();

            View groupView = inflater.inflate(R.layout.item_data_expandable,
                    binding.containerLembretes, false);
            TextView     dataHeader   = groupView.findViewById(R.id.text_data_header);
            ImageView    deleteGroup  = groupView.findViewById(R.id.icon_delete_group);
            LinearLayout containerDia = groupView.findViewById(R.id.container_lembretes_do_dia);

            dataHeader.setText(DataLembrete.porExtenso(data));
            deleteGroup.setVisibility(View.GONE);

            for (LembreteInstancia inst : dia.getValue()) {
                View itemView = inflater.inflate(R.layout.item_lembrete_edit, containerDia, false);
                TextView  lembreteText     = itemView.findViewById(R.id.text_lembrete);
                ImageView deleteItemIcon   = itemView.findViewById(R.id.icon_delete_item);
                ImageView concluirItemIcon = itemView.findViewById(R.id.icon_concluir_item);
                ImageView iconRecorrencia  = itemView.findViewById(R.id.icon_recorrencia);

                if ("DIARIA".equals(inst.tipoRecorrencia)) {
                    iconRecorrencia.setVisibility(View.VISIBLE);
                    iconRecorrencia.setColorFilter(Color.parseColor("#4FC3F7"), PorterDuff.Mode.SRC_IN);
                } else if ("SEMANAL".equals(inst.tipoRecorrencia)) {
                    iconRecorrencia.setVisibility(View.VISIBLE);
                    iconRecorrencia.setColorFilter(Color.parseColor("#81C784"), PorterDuff.Mode.SRC_IN);
                } else {
                    iconRecorrencia.setVisibility(View.INVISIBLE);
                }

                String statusIcon;
                if (inst.isConcluido()) {
                    statusIcon = "✓";
                    lembreteText.setTextColor(Color.parseColor("#4CAF50"));
                } else if ("IGNORADO".equals(inst.status)) {
                    statusIcon = "✗";
                    lembreteText.setTextColor(Color.parseColor("#8EADD4"));
                } else {
                    statusIcon = "○";
                    lembreteText.setTextColor(Color.WHITE);
                }

                lembreteText.setText(String.format(Locale.getDefault(), "%s %s - %s",
                        statusIcon, inst.getHorarioFormatado(), inst.titulo));

                if (estado.editando) {
                    deleteItemIcon.setVisibility(View.VISIBLE);
                    deleteItemIcon.setColorFilter(
                            ContextCompat.getColor(getContext(), R.color.red_dark),
                            PorterDuff.Mode.SRC_IN);
                    deleteItemIcon.setOnClickListener(v -> confirmarExclusao(inst));

                    if (!inst.isConcluido()) {
                        concluirItemIcon.setVisibility(View.VISIBLE);
                        concluirItemIcon.setImageResource(android.R.drawable.checkbox_off_background);
                        concluirItemIcon.setColorFilter(
                                Color.parseColor("#4FC3F7"), PorterDuff.Mode.SRC_IN);
                        concluirItemIcon.setOnClickListener(v -> {
                            concluirItemIcon.setImageResource(android.R.drawable.checkbox_on_background);
                            concluirItemIcon.setColorFilter(
                                    ContextCompat.getColor(getContext(), R.color.green_dark),
                                    PorterDuff.Mode.SRC_IN);
                            concluirItemIcon.setEnabled(false);
                            concluirItemIcon.postDelayed(() -> viewModel.concluir(inst), 400);
                        });
                    } else {
                        concluirItemIcon.setVisibility(View.GONE);
                    }

                    lembreteText.setOnClickListener(v -> viewModel.abrirEdicao(inst.templateId));
                } else {
                    deleteItemIcon.setVisibility(View.GONE);
                    concluirItemIcon.setVisibility(View.GONE);
                    lembreteText.setOnClickListener(null);
                }

                containerDia.addView(itemView);
            }

            containerDia.setVisibility(viewModel.diaAberto(data) ? View.VISIBLE : View.GONE);
            dataHeader.setOnClickListener(v ->
                    containerDia.setVisibility(viewModel.alternarDia(data) ? View.VISIBLE : View.GONE));

            binding.containerLembretes.addView(groupView);
        }
    }

    private void mostrarSkeleton() {
        if (binding == null) return;
        if (!skeletonInflado) {
            shimmerLayout = (ShimmerFrameLayout) binding.skeletonStub.inflate();
            skeletonInflado = true;
        }
        shimmerLayout.setVisibility(View.VISIBLE);
        shimmerLayout.startShimmer();
        getScrollViewLista().setVisibility(View.GONE);
    }

    private void esconderSkeleton() {
        if (binding == null) return;
        if (shimmerLayout != null) {
            shimmerLayout.stopShimmer();
            shimmerLayout.setVisibility(View.GONE);
        }
        getScrollViewLista().setVisibility(View.VISIBLE);
    }

    private View getScrollViewLista() {
        return binding.getRoot().findViewById(R.id.scroll_lista_lembretes);
    }

    // ── Janelas ───────────────────────────────────────────────────────────────

    private void escolherPeriodo() {
        String[] opcoes = {"Últimos 7 dias", "Últimos 15 dias", "Últimos 30 dias", "Últimos 60 dias"};
        int[] valores = {7, 15, 30, 60};
        int periodo = viewModel.estado().getValue().periodo;
        int indexAtual = 0;
        for (int i = 0; i < valores.length; i++) {
            if (valores[i] == periodo) { indexAtual = i; break; }
        }
        new AlertDialog.Builder(requireContext(), R.style.DialogTheme)
                .setTitle("Exibir lembretes de:")
                .setSingleChoiceItems(opcoes, indexAtual, (dialog, which) -> {
                    dialog.dismiss();
                    viewModel.trocarPeriodo(valores[which]);
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private void confirmarExclusao(LembreteInstancia inst) {
        if (inst == null || inst.templateId == null) return;

        boolean isRecorrente = "DIARIA".equals(inst.tipoRecorrencia)
                || "SEMANAL".equals(inst.tipoRecorrencia);

        if (!isRecorrente) {
            new AlertDialog.Builder(requireContext(), R.style.DialogTheme)
                    .setTitle("Excluir Lembrete")
                    .setMessage("Deseja excluir este lembrete?")
                    .setPositiveButton("Excluir", (d, w) -> viewModel.excluir(inst.templateId))
                    .setNegativeButton("Cancelar", null)
                    .show();
            return;
        }

        final int[] opcaoSelecionada = {0};
        String[] opcoes = {
                "Somente este dia",
                "Este e todos os próximos",
                "Todos os dias (excluir tudo)"
        };

        new AlertDialog.Builder(requireContext(), R.style.DialogTheme)
                .setTitle("Excluir lembrete recorrente")
                .setSingleChoiceItems(opcoes, 0, (dialog, which) -> opcaoSelecionada[0] = which)
                .setPositiveButton("Excluir", (dialog, w) -> {
                    switch (opcaoSelecionada[0]) {
                        case 0: viewModel.excluirDia(inst);          break;
                        case 1: viewModel.excluirDiaEProximos(inst); break;
                        case 2: viewModel.excluir(inst.templateId);  break;
                    }
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private void setupCard(CardLembreteStatBinding b, String title, int count,
                           int iconRes, int bgRes, int tintColorRes) {
        b.statTitle.setText(title);
        b.statCount.setText(String.valueOf(count));
        b.statIcon.setImageResource(iconRes);
        b.statIcon.setBackgroundResource(bgRes);
        b.statIcon.setColorFilter(ContextCompat.getColor(getContext(), tintColorRes),
                PorterDuff.Mode.SRC_IN);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        fecharJanela(); // o que foi digitado continua no ViewModel
        skeletonInflado = false; // a próxima view tem outro skeleton
        shimmerLayout = null;
        binding = null;
    }
}
