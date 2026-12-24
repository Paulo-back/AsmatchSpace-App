package br.fmu.projetoasthmaspace.Presentation.ActivityView;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

import br.fmu.projetoasthmaspace.Core.Domain.Lembretes.LembreteInstancia;
import br.fmu.projetoasthmaspace.R;

public class TarefasAdapter extends RecyclerView.Adapter<TarefasAdapter.TarefaViewHolder> {

    public interface OnTarefaConcluidaListener {
        void onTarefaConcluida(LembreteInstancia tarefa);
    }

    private List<LembreteInstancia> lista = new ArrayList<>();
    private final OnTarefaConcluidaListener listener;

    public TarefasAdapter(OnTarefaConcluidaListener listener) {
        this.listener = listener;
    }

    /**
     * Redesenha só as linhas que mudaram: as outras podem estar com a marcação em andamento.
     * A comparação é feita na hora, e não em segundo plano, porque uma tarefa que sai e volta logo
     * (falha ao concluir) precisa ser desenhada de novo para ficar desmarcada.
     */
    public void mostrar(List<LembreteInstancia> nova) {
        List<LembreteInstancia> antiga = lista;
        lista = nova;
        DiffUtil.calculateDiff(new DiffUtil.Callback() {
            @Override
            public int getOldListSize() {
                return antiga.size();
            }

            @Override
            public int getNewListSize() {
                return nova.size();
            }

            @Override
            public boolean areItemsTheSame(int a, int n) {
                return antiga.get(a).instanciaId.equals(nova.get(n).instanciaId);
            }

            @Override
            public boolean areContentsTheSame(int a, int n) {
                return texto(antiga.get(a)).equals(texto(nova.get(n)));
            }
        }).dispatchUpdatesTo(this);
    }

    private static String texto(LembreteInstancia tarefa) {
        return tarefa.titulo + " - " + tarefa.getHorarioFormatado();
    }

    @NonNull
    @Override
    public TarefaViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_tarefa_checkbox, parent, false);
        return new TarefaViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull TarefaViewHolder holder, int position) {
        LembreteInstancia tarefa = lista.get(position);

        holder.checkbox.setOnCheckedChangeListener(null);
        holder.checkbox.setEnabled(false);
        holder.checkbox.setText(texto(tarefa));
        holder.checkbox.setChecked(false);
        holder.checkbox.jumpDrawablesToCurrentState();
        holder.checkbox.setEnabled(true);

        holder.checkbox.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (isChecked) {
                buttonView.setEnabled(false); // evita duplo clique durante o delay
                buttonView.postDelayed(() -> listener.onTarefaConcluida(tarefa), 400);
            }
        });
    }

    @Override
    public int getItemCount() {
        return lista.size();
    }

    public static class TarefaViewHolder extends RecyclerView.ViewHolder {
        CheckBox checkbox;

        public TarefaViewHolder(@NonNull View itemView) {
            super(itemView);
            checkbox = itemView.findViewById(R.id.checkbox_tarefa);
        }
    }
}