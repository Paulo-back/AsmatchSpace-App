package br.fmu.projetoasthmaspace.Presentation.Fragment;

import android.content.ActivityNotFoundException;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.FileProvider;
import androidx.fragment.app.Fragment;

import com.facebook.shimmer.ShimmerFrameLayout;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;
import java.util.concurrent.atomic.AtomicInteger;

import br.fmu.projetoasthmaspace.Core.Domain.Diario.DiarioParser;
import br.fmu.projetoasthmaspace.Core.Domain.Diario.DiarioRequest;
import br.fmu.projetoasthmaspace.Core.Domain.Diario.DiarioResponse;
import br.fmu.projetoasthmaspace.Core.Domain.Diario.HistoricoDiario;
import br.fmu.projetoasthmaspace.Core.Util.PaginaResponse;
import br.fmu.projetoasthmaspace.R;
import br.fmu.projetoasthmaspace.Data.Service.Client.ApiClient;
import br.fmu.projetoasthmaspace.Data.Service.Client.ApiService;
import br.fmu.projetoasthmaspace.databinding.FragmentDiarioSintomasBinding;
import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class DiarioSintomasFragment extends Fragment {

    private FragmentDiarioSintomasBinding binding;
    private HistoricoDiario diario = new HistoricoDiario();
    private List<DiarioResponse> hoje;
    private String token;
    private ApiService api;
    private boolean isEditMode = false;

    private Spinner spinnerPeriodo;
    private Button btnBaixarPdf;
    private int periodoSelecionado = 1;
    private boolean isDownloadingPdf = false;

    private Call<PaginaResponse<DiarioResponse>> carregamento;

    // ── Skeleton ──────────────────────────────────────────────────────────────
    private ShimmerFrameLayout shimmerLayout;
    private boolean skeletonInflado = false;
    // ─────────────────────────────────────────────────────────────────────────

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

        SharedPreferences prefs = requireActivity()
                .getSharedPreferences("APP", Context.MODE_PRIVATE);
        token = prefs.getString("TOKEN", null);
        api = ApiClient.getApiService(requireContext());

        inicializarControles();

        binding.fabAdicionarSintoma.setOnClickListener(v -> showNovoSintomaDialog());
        binding.fabEditarSintoma.setOnClickListener(v -> toggleEditMode());

        mostrarSkeleton();
        recarregarDiario();
    }

    // ── Skeleton helpers ──────────────────────────────────────────────────────

    private void mostrarSkeleton() {
        if (binding == null) return;
        if (!skeletonInflado) {
            shimmerLayout = (ShimmerFrameLayout) binding.skeletonStub.inflate();
            skeletonInflado = true;
        }
        shimmerLayout.setVisibility(View.VISIBLE);
        shimmerLayout.startShimmer();
        binding.scrollDiario.setVisibility(View.GONE);
    }

    private void esconderSkeleton() {
        if (binding == null) return;
        if (shimmerLayout != null) {
            shimmerLayout.stopShimmer();
            shimmerLayout.setVisibility(View.GONE);
        }
        binding.scrollDiario.setVisibility(View.VISIBLE);
    }

    // ─────────────────────────────────────────────────────────────────────────

    private void inicializarControles() {
        spinnerPeriodo = binding.getRoot().findViewById(R.id.spinner_periodo);
        btnBaixarPdf   = binding.getRoot().findViewById(R.id.btn_baixar_pdf);
        configurarSpinnerPeriodo();
        configurarBotaoPdf();
    }

    private void configurarSpinnerPeriodo() {
        String[] periodos = {
                "Último mês", "Últimos 2 meses", "Últimos 3 meses",
                "Últimos 6 meses", "Últimos 9 meses", "Último ano"
        };

        ArrayAdapter<String> adapter = new ArrayAdapter<String>(
                requireContext(), android.R.layout.simple_spinner_item, periodos) {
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
        spinnerPeriodo.setAdapter(adapter);
        spinnerPeriodo.setSelection(0);

        final boolean[] primeiraSelecao = {true};
        spinnerPeriodo.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (view instanceof TextView)
                    ((TextView) view).setTextColor(getResources().getColor(R.color.white, null));
                if (primeiraSelecao[0]) { primeiraSelecao[0] = false; return; }
                switch (position) {
                    case 0: periodoSelecionado = 1;  break;
                    case 1: periodoSelecionado = 2;  break;
                    case 2: periodoSelecionado = 3;  break;
                    case 3: periodoSelecionado = 6;  break;
                    case 4: periodoSelecionado = 9;  break;
                    case 5: periodoSelecionado = 12; break;
                }
                filtrarDiarioPorPeriodo();
                carregarDiario();
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });
    }

    private void configurarBotaoPdf() {
        btnBaixarPdf.setOnClickListener(v -> {
            if (!isDownloadingPdf) baixarPdfDaApi();
        });
    }

    private void filtrarDiarioPorPeriodo() {
        atualizarTelaComDados(diario.desde(inicioDoPeriodo()));
    }

    private String inicioDoPeriodo() {
        return DiarioParser.mesesAtras(periodoSelecionado, System.currentTimeMillis());
    }

    private void baixarPdfDaApi() {
        isDownloadingPdf = true;
        btnBaixarPdf.setEnabled(false);
        btnBaixarPdf.setText("Baixando...");

        api.gerarPdfDiario(periodoSelecionado).enqueue(new Callback<ResponseBody>() {
            @Override
            public void onResponse(Call<ResponseBody> call, Response<ResponseBody> response) {
                if (!isAdded()) return;
                if (response.isSuccessful() && response.body() != null) {
                    salvarPdf(response.body());
                    return;
                }
                // 204: o servidor não tem registros no período
                mostrarErro(response.code() == 204
                        ? "Não há registros neste período."
                        : "Não foi possível baixar o PDF. Tente de novo.");
                restaurarBotaoPdf();
            }
            @Override
            public void onFailure(Call<ResponseBody> call, Throwable t) {
                if (!isAdded()) return;
                mostrarErro("Falha na conexão. Tente de novo.");
                restaurarBotaoPdf();
            }
        });
    }

    private void salvarPdf(ResponseBody body) {
        try {
            String nomeArquivo = String.format("diario_sintomas_%dmeses_%d.pdf",
                    periodoSelecionado, System.currentTimeMillis());
            Uri uriArquivo;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ContentValues values = new ContentValues();
                values.put(MediaStore.Downloads.DISPLAY_NAME, nomeArquivo);
                values.put(MediaStore.Downloads.MIME_TYPE, "application/pdf");
                values.put(MediaStore.Downloads.IS_PENDING, 1);
                ContentResolver resolver = requireContext().getContentResolver();
                uriArquivo = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
                if (uriArquivo == null) throw new Exception("Falha ao criar arquivo no MediaStore");
                try (OutputStream os = resolver.openOutputStream(uriArquivo)) {
                    os.write(body.bytes());
                }
                values.clear();
                values.put(MediaStore.Downloads.IS_PENDING, 0);
                resolver.update(uriArquivo, values, null, null);
            } else {
                File dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
                File arquivo = new File(dir, nomeArquivo);
                try (FileOutputStream os = new FileOutputStream(arquivo)) {
                    os.write(body.bytes());
                }
                uriArquivo = Uri.fromFile(arquivo);
            }
            Toast.makeText(getContext(), "PDF salvo em Downloads", Toast.LENGTH_LONG).show();
            abrirPdf(uriArquivo);
        } catch (Exception e) {
            e.printStackTrace();
            mostrarErro("Erro ao salvar PDF: " + e.getMessage());
        } finally {
            restaurarBotaoPdf();
        }
    }

    private void abrirPdf(Uri uri) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(uri, "application/pdf");
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(getContext(),
                    "Nenhum aplicativo para abrir PDF. Arquivo salvo em Downloads.",
                    Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            e.printStackTrace();
            mostrarErro("Erro ao abrir PDF: " + e.getMessage());
        }
    }

    private void abrirPdf(File arquivo) {
        try {
            Uri uri = FileProvider.getUriForFile(requireContext(),
                    requireContext().getPackageName() + ".fileprovider", arquivo);
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(uri, "application/pdf");
            intent.setFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            if (intent.resolveActivity(requireContext().getPackageManager()) != null)
                startActivity(intent);
            else
                Toast.makeText(getContext(), "Nenhum aplicativo disponível para abrir PDF",
                        Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            e.printStackTrace();
            mostrarErro("Erro ao abrir PDF: " + e.getMessage());
        }
    }

    private void restaurarBotaoPdf() {
        if (!isAdded()) return;
        isDownloadingPdf = false;
        btnBaixarPdf.setEnabled(true);
        btnBaixarPdf.setText("PDF");
    }

    private void mostrarErro(String mensagem) {
        if (!isAdded()) return;
        Toast.makeText(getContext(), mensagem, Toast.LENGTH_LONG).show();
    }

    private void toggleEditMode() {
        if (isEditMode) {
            salvarAlteracoes();
        } else {
            isEditMode = true;
            binding.fabEditarSintoma.setImageResource(R.drawable.ic_save);
            binding.fabAdicionarSintoma.setVisibility(View.GONE);
            exibirAnotacoes(binding.containerAnotacoesHoje, hoje, true);
            binding.scrollDiario.scrollTo(0, 0); // as anotações de hoje ficam no topo
        }
    }

    /** Baixa página por página até cobrir o período escolhido. */
    private void carregarDiario() {
        if (carregamento != null || !diario.faltaCarregar(inicioDoPeriodo())) return;

        carregamento = api.listarDiario(diario.proximaPagina(), HistoricoDiario.TAMANHO_PAGINA);
        carregamento.enqueue(new Callback<PaginaResponse<DiarioResponse>>() {
            @Override
            public void onResponse(Call<PaginaResponse<DiarioResponse>> call,
                                   Response<PaginaResponse<DiarioResponse>> response) {
                if (call != carregamento || !isAdded() || binding == null) return;
                carregamento = null;

                if (response.isSuccessful() && response.body() != null) {
                    diario.adicionar(response.body().getContent(), response.body().isLast());
                    filtrarDiarioPorPeriodo();
                    esconderSkeleton(); // ← só após renderizar
                    carregarDiario();
                } else {
                    Toast.makeText(getContext(), "Erro ao carregar diário", Toast.LENGTH_SHORT).show();
                    esconderSkeleton(); // ← evita tela travada
                }
            }

            @Override
            public void onFailure(Call<PaginaResponse<DiarioResponse>> call, Throwable t) {
                if (call != carregamento || !isAdded() || binding == null) return;
                carregamento = null;
                Toast.makeText(getContext(), "Falha na conexão", Toast.LENGTH_SHORT).show();
                esconderSkeleton(); // ← evita tela travada
            }
        });
    }

    private void cancelarCarregamento() {
        if (carregamento != null) carregamento.cancel();
        carregamento = null;
    }

    private void recarregarDiario() {
        cancelarCarregamento();
        diario = new HistoricoDiario();
        // Mostra skeleton apenas se vier de um recarregamento com tela já visível
        // (onViewCreated já chama mostrarSkeleton() antes de recarregarDiario())
        carregarDiario();
    }

    private void atualizarTelaComDados(List<DiarioResponse> dados) {
        if (dados == null || binding == null) return;

        SimpleDateFormat dfHoje = new SimpleDateFormat("dd 'de' MMMM", new Locale("pt", "BR"));
        dfHoje.setTimeZone(TimeZone.getTimeZone("America/Sao_Paulo"));

        Date agora = Calendar.getInstance(TimeZone.getTimeZone("America/Sao_Paulo")).getTime();
        binding.textDataAtual.setText(dfHoje.format(agora));

        List<DiarioResponse> deHoje = new ArrayList<>();
        // Mantém a ordem do servidor: do dia mais recente para o mais antigo
        Map<String, List<DiarioResponse>> anteriores = new LinkedHashMap<>();

        for (DiarioResponse d : dados) {
            if (DiarioParser.isToday(d.getData())) {
                deHoje.add(d);
            } else {
                if (!anteriores.containsKey(d.getData()))
                    anteriores.put(d.getData(), new ArrayList<>());
                anteriores.get(d.getData()).add(d);
            }
        }

        // Durante a edição, redesenhar apagaria o que a pessoa está digitando
        if (!isEditMode) {
            hoje = deHoje;
            exibirAnotacoes(binding.containerAnotacoesHoje, hoje, false);
        }
        exibirDatasAnteriores(anteriores);
    }

    private void exibirAnotacoes(LinearLayout container,
                                 List<DiarioResponse> lista,
                                 boolean editMode) {
        container.removeAllViews();
        if (getContext() == null || lista == null) return;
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
                        .setOnClickListener(v -> excluirAnotacao(resp.getId(), container, itemView));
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
            itemView.setTag(resp);
            container.addView(itemView);
        }
    }

    private void exibirDatasAnteriores(Map<String, List<DiarioResponse>> map) {
        if (binding == null) return;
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

    private void showNovoSintomaDialog() {
        View tela = getLayoutInflater().inflate(R.layout.dialog_novo_sintoma, null);
        EditText titulo    = tela.findViewById(R.id.edit_text_titulo_sintoma);
        EditText descricao = tela.findViewById(R.id.edit_text_descricao_sintoma);

        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setView(tela)
                .setPositiveButton("Salvar", null)
                .setNegativeButton("Cancelar", null)
                .create();
        // Um toque fora da janela não descarta o que foi digitado
        dialog.setCanceledOnTouchOutside(false);
        dialog.show();

        // Horário da primeira tentativa: ao repetir, o servidor reconhece o mesmo registro
        final Date[] momento = {null};
        // Definido aqui, e não no Builder, para a janela só fechar quando o servidor confirmar
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String textoTitulo    = titulo.getText().toString().trim();
            String textoDescricao = descricao.getText().toString().trim();
            String intensidade    = intensidadeEscolhida(tela);
            if (textoTitulo.isEmpty() || textoDescricao.isEmpty() || intensidade == null) {
                Toast.makeText(getContext(), "Preencha todos os campos e escolha a intensidade",
                        Toast.LENGTH_SHORT).show();
                return;
            }
            if (momento[0] == null) momento[0] = new Date();
            registrarSintoma(dialog, momento[0], textoTitulo, intensidade, textoDescricao);
        });
    }

    private static String intensidadeEscolhida(View tela) {
        RadioGroup grupo = tela.findViewById(R.id.radio_group_intensidade);
        RadioButton escolhido = grupo.findViewById(grupo.getCheckedRadioButtonId());
        return escolhido != null ? escolhido.getText().toString() : null;
    }

    private static void marcarIntensidade(View tela, String intensidade) {
        RadioGroup grupo = tela.findViewById(R.id.radio_group_intensidade);
        for (int i = 0; i < grupo.getChildCount(); i++) {
            RadioButton opcao = (RadioButton) grupo.getChildAt(i);
            if (opcao.getText().toString().equals(intensidade)) grupo.check(opcao.getId());
        }
    }

    private void registrarSintoma(AlertDialog dialog, Date momento, String titulo,
                                  String intensidade, String descricao) {
        SimpleDateFormat dfData = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        SimpleDateFormat dfHora = new SimpleDateFormat("HH:mm:ss",   Locale.US);
        dfData.setTimeZone(TimeZone.getTimeZone("America/Sao_Paulo"));
        dfHora.setTimeZone(TimeZone.getTimeZone("America/Sao_Paulo"));

        Button salvar = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        salvar.setEnabled(false);
        salvar.setText("Salvando...");

        api.registrarSintoma(new DiarioRequest(dfData.format(momento), dfHora.format(momento),
                titulo, intensidade, descricao)).enqueue(new Callback<Void>() {
            @Override
            public void onResponse(Call<Void> call, Response<Void> r) {
                if (!isAdded() || binding == null) return;
                if (!r.isSuccessful()) {
                    falhou("Não foi possível salvar o sintoma. Tente de novo.");
                    return;
                }
                dialog.dismiss();
                Toast.makeText(getContext(), "Sintoma registrado!", Toast.LENGTH_SHORT).show();
                binding.scrollDiario.scrollTo(0, 0);
                mostrarSkeleton();
                recarregarDiario();
            }
            @Override
            public void onFailure(Call<Void> call, Throwable t) {
                if (!isAdded() || binding == null) return;
                falhou("Falha na conexão. O sintoma não foi confirmado, tente de novo.");
            }

            private void falhou(String mensagem) {
                salvar.setEnabled(true);
                salvar.setText("Salvar");
                mostrarErro(mensagem);
            }
        });
    }

    private void salvarAlteracoes() {
        final List<View> alterados = new ArrayList<>();
        final List<DiarioRequest> requests = new ArrayList<>();
        int count = binding.containerAnotacoesHoje.getChildCount();

        for (int i = 0; i < count; i++) {
            View itemView = binding.containerAnotacoesHoje.getChildAt(i);
            DiarioResponse original = (DiarioResponse) itemView.getTag();
            if (original == null) continue;

            EditText editTitulo    = itemView.findViewById(R.id.edit_titulo_sintoma);
            EditText editDescricao = itemView.findViewById(R.id.edit_descricao_sintoma);
            String titulo      = editTitulo.getText().toString().trim();
            String descricao   = editDescricao.getText().toString().trim();
            String intensidade = intensidadeEscolhida(itemView);

            boolean mudou = !titulo.equals(original.getTitulo())
                    || !descricao.equals(original.getDescricao())
                    || (intensidade != null && !intensidade.equals(original.getIntensidade()));
            if (!mudou) continue;
            if (titulo.isEmpty() || descricao.isEmpty()) {
                (titulo.isEmpty() ? editTitulo : editDescricao).setError("Preencha este campo");
                return;
            }

            if (intensidade == null) intensidade = original.getIntensidade();
            alterados.add(itemView);
            requests.add(intensidade != null
                    ? new DiarioRequest(original.getData(), original.getHorario(), titulo, intensidade, descricao)
                    // Registro antigo sem intensidade escolhida: continua no formato antigo
                    : new DiarioRequest(original.getData(), original.getHorario(), null, titulo, descricao));
        }

        if (alterados.isEmpty()) { sairDaEdicao(); return; }

        binding.fabEditarSintoma.setEnabled(false);
        AtomicInteger pendentes = new AtomicInteger(alterados.size());
        AtomicInteger falhas    = new AtomicInteger();

        for (int i = 0; i < alterados.size(); i++) {
            View itemView = alterados.get(i);
            Long id = ((DiarioResponse) itemView.getTag()).getId();

            api.atualizarDiario(id, requests.get(i)).enqueue(new Callback<DiarioResponse>() {
                @Override
                public void onResponse(Call<DiarioResponse> call, Response<DiarioResponse> response) {
                    // Atualiza o original, para uma nova tentativa enviar só o que faltou
                    if (response.isSuccessful() && response.body() != null) itemView.setTag(response.body());
                    else falhas.incrementAndGet();
                    if (pendentes.decrementAndGet() == 0) concluirEdicao(falhas.get());
                }
                @Override
                public void onFailure(Call<DiarioResponse> call, Throwable t) {
                    falhas.incrementAndGet();
                    if (pendentes.decrementAndGet() == 0) concluirEdicao(falhas.get());
                }
            });
        }
    }

    /** Com falha, continua na edição para não perder o texto. */
    private void concluirEdicao(int falhas) {
        if (!isAdded() || binding == null) return;
        binding.fabEditarSintoma.setEnabled(true);
        if (falhas > 0) {
            mostrarErro("Não foi possível salvar " + falhas
                    + (falhas == 1 ? " anotação" : " anotações") + ". Tente de novo.");
            return;
        }
        Toast.makeText(getContext(), "Alterações salvas com sucesso!", Toast.LENGTH_SHORT).show();
        sairDaEdicao();
    }

    private void sairDaEdicao() {
        isEditMode = false;
        binding.fabEditarSintoma.setImageResource(R.drawable.ic_edit);
        binding.fabAdicionarSintoma.setVisibility(View.VISIBLE);
        mostrarSkeleton();
        recarregarDiario();
    }

    private void excluirAnotacao(Long id, LinearLayout container, View itemView) {
        new AlertDialog.Builder(getContext())
                .setTitle("Excluir Anotação")
                .setMessage("Tem certeza que deseja excluir esta anotação?")
                .setPositiveButton("Excluir", (dialog, which) ->
                        api.deletarDiario(id).enqueue(new Callback<Void>() {
                            @Override
                            public void onResponse(Call<Void> call, Response<Void> response) {
                                if (!isAdded() || binding == null) return;
                                if (response.isSuccessful()) {
                                    Toast.makeText(getContext(), "Anotação excluída",
                                            Toast.LENGTH_SHORT).show();
                                    // Tira só este item, para não perder a edição dos outros
                                    diario.remover(id);
                                    container.removeView(itemView);
                                } else {
                                    Toast.makeText(getContext(), "Falha ao excluir anotação",
                                            Toast.LENGTH_SHORT).show();
                                }
                            }
                            @Override
                            public void onFailure(Call<Void> call, Throwable t) {
                                if (!isAdded()) return;
                                Toast.makeText(getContext(), "Falha ao excluir anotação",
                                        Toast.LENGTH_SHORT).show();
                            }
                        }))
                .setNegativeButton("Cancelar", null)
                .show();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        cancelarCarregamento();
        isEditMode = false;
        skeletonInflado = false; // a próxima view tem outro skeleton
        shimmerLayout = null;
        binding = null;
    }
}