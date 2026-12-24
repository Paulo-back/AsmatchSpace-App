package br.fmu.projetoasthmaspace.Presentation.ActivityView;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.facebook.shimmer.ShimmerFrameLayout;

import br.fmu.projetoasthmaspace.Core.Domain.Lembretes.LembreteInstancia;
import br.fmu.projetoasthmaspace.Presentation.ViewModel.EstadoTarefas;
import br.fmu.projetoasthmaspace.Presentation.ViewModel.TarefasViewModel;
import br.fmu.projetoasthmaspace.R;
import br.fmu.projetoasthmaspace.databinding.ActivityTarefasBinding;

/** Só desenha o estado do {@link TarefasViewModel} e repassa os toques para ele. */
public class TarefasActivity extends Fragment {

    private ActivityTarefasBinding binding;
    private TarefasViewModel viewModel;
    private TarefasAdapter adapter;

    private ShimmerFrameLayout shimmerLayout;
    private boolean skeletonInflado = false;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = ActivityTarefasBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this, new TarefasViewModel.Fabrica(requireContext()))
                .get(TarefasViewModel.class);

        adapter = new TarefasAdapter(viewModel::concluir);
        binding.recyclerTarefas.setLayoutManager(new LinearLayoutManager(getContext()));
        binding.recyclerTarefas.setItemAnimator(null);
        binding.recyclerTarefas.setAdapter(adapter);

        viewModel.estado().observe(getViewLifecycleOwner(), this::desenhar);
        viewModel.mensagem().observe(getViewLifecycleOwner(), texto -> {
            if (texto == null) return;
            Toast.makeText(getContext(), texto, Toast.LENGTH_LONG).show();
            viewModel.mensagemMostrada();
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

    // ── Desenho ───────────────────────────────────────────────────────────────

    private void desenhar(EstadoTarefas estado) {
        binding.contadorTarefas.setText(estado.resumo);
        adapter.mostrar(estado.pendentes);
        desenharConcluidas(estado);

        if (estado.carregando) mostrarSkeleton();
        else esconderSkeleton();
    }

    private void desenharConcluidas(EstadoTarefas estado) {
        int visibilidade = estado.concluidas.isEmpty() ? View.GONE : View.VISIBLE;
        binding.tituloConcluidas.setVisibility(visibilidade);
        binding.containerConcluidas.setVisibility(visibilidade);
        binding.containerConcluidas.removeAllViews();

        LayoutInflater inflater = LayoutInflater.from(getContext());

        for (LembreteInstancia inst : estado.concluidas) {
            View item = inflater.inflate(R.layout.item_tarefa_concluida,
                    binding.containerConcluidas, false);
            CheckBox checkbox = item.findViewById(R.id.checkbox_concluida);

            checkbox.setText(inst.getHorarioFormatado() + " — " + inst.titulo);
            checkbox.setChecked(true);
            checkbox.setPaintFlags(
                    checkbox.getPaintFlags() | android.graphics.Paint.STRIKE_THRU_TEXT_FLAG);

            checkbox.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if (!isChecked) viewModel.reabrir(inst);
            });

            binding.containerConcluidas.addView(item);
        }
    }

    // ── Skeleton ──────────────────────────────────────────────────────────────

    private void mostrarSkeleton() {
        if (binding == null) return;
        if (!skeletonInflado) {
            shimmerLayout = (ShimmerFrameLayout) binding.skeletonStub.inflate();
            skeletonInflado = true;
        }
        shimmerLayout.setVisibility(View.VISIBLE);
        shimmerLayout.startShimmer();
        binding.scrollTarefas.setVisibility(View.GONE);
    }

    private void esconderSkeleton() {
        if (binding == null) return;
        if (shimmerLayout != null) {
            shimmerLayout.stopShimmer();
            shimmerLayout.setVisibility(View.GONE);
        }
        binding.scrollTarefas.setVisibility(View.VISIBLE);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        skeletonInflado = false; // a próxima view tem outro skeleton
        shimmerLayout = null;
        adapter = null;
        binding = null;
    }
}
