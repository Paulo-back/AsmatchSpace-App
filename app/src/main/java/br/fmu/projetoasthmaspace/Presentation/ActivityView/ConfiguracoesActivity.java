package br.fmu.projetoasthmaspace.Presentation.ActivityView;

import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;


import androidx.core.content.ContextCompat;

import br.fmu.projetoasthmaspace.Core.Util.PermissoesLembrete;
import br.fmu.projetoasthmaspace.Data.worker.NotificacaoScheduler;
import br.fmu.projetoasthmaspace.Core.Session.UserSessionManager;
import br.fmu.projetoasthmaspace.Data.worker.LembreteScheduler;
import br.fmu.projetoasthmaspace.R;
import br.fmu.projetoasthmaspace.Data.Service.Client.ApiClient;
import br.fmu.projetoasthmaspace.Data.Service.Client.ApiService;
import br.fmu.projetoasthmaspace.exception.ErroPadrao;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ConfiguracoesActivity extends BaseActivity  {

    private static final String PREFS_CONFIG      = "CONFIG";
    private static final String KEY_NOTIFICACOES  = "notificacoes_ativas";
    private static final String KEY_LEMBRETES     = "lembretes_ativos";
    private static final String KEY_TEMA          = "tema_escuro";

    private SharedPreferences prefs;
    private UserSessionManager session;

    private TextView txtStatusNotif;
    private TextView txtStatusLembretes;
    private TextView txtStatusTema;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_configuracoes);

        prefs   = getSharedPreferences(PREFS_CONFIG, MODE_PRIVATE);
        session = new UserSessionManager(this);

        txtStatusNotif      = findViewById(R.id.txtStatusNotif);
        txtStatusLembretes  = findViewById(R.id.txtStatusLembretes);

        findViewById(R.id.btnVoltar).setOnClickListener(v -> finish());

        setupNotificacoes();
        setupLembretes();
//        setupTema();
        setupAlterarSenha();
        setupExcluirConta();
        setupSobreApp();
        setupLogout();

        setupLocalizacao();

    }

    private void setupLocalizacao() {
        findViewById(R.id.btnPermissaoLocalizacao).setOnClickListener(v -> {
            Intent intent = new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
            intent.setData(android.net.Uri.fromParts("package", getPackageName(), null));
            startActivity(intent);
        });
    }

    // ── NOTIFICAÇÕES DE QUALIDADE DO AR ───────────────────────────
    private void setupNotificacoes() {
        findViewById(R.id.toggleNotificacoes).setOnClickListener(v -> {
            if (abrirSeBloqueado(KEY_NOTIFICACOES, PermissoesLembrete.CANAL_AR)) return;

            boolean novo = !prefs.getBoolean(KEY_NOTIFICACOES, true);
            prefs.edit().putBoolean(KEY_NOTIFICACOES, novo).apply();
            atualizarStatusNotificacoes();

            if (novo) {
                NotificacaoScheduler.agendarVerificacaoAr(this);
                Toast.makeText(this, "Notificações do ar ativadas", Toast.LENGTH_SHORT).show();
            } else {
                NotificacaoScheduler.cancelar(this);
                Toast.makeText(this, "Notificações do ar desativadas", Toast.LENGTH_SHORT).show();
            }
        });
    }

    // ── LEMBRETES DE MEDICAÇÃO ────────────────────────────────────
    private void setupLembretes() {
        findViewById(R.id.toggleLembretes).setOnClickListener(v -> {
            if (abrirSeBloqueado(KEY_LEMBRETES, PermissoesLembrete.CANAL_LEMBRETES)) return;

            boolean novo = !prefs.getBoolean(KEY_LEMBRETES, true);
            prefs.edit().putBoolean(KEY_LEMBRETES, novo).apply();
            atualizarStatusNotificacoes();
            if (novo) LembreteScheduler.reagendarTodos(this, true);

            String msg = novo ? "Lembretes de medicação ativados" : "Lembretes de medicação desativados";
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
            // Desligado, o LembreteReceiver não notifica, mas continua agendando os próximos
        });
    }


    // ── ALTERAR SENHA ─────────────────────────────────────────────
    private void setupAlterarSenha() {
        findViewById(R.id.btnAlterarSenha).setOnClickListener(v ->
                startActivity(new Intent(this, AlterarSenhaActivity.class))
        );
    }

    // ── EXCLUIR CONTA ─────────────────────────────────────────────
    private void excluirConta() {
        ApiService api = ApiClient.getApiService(this);
        Long clienteId = session.getClienteId();

        if (clienteId == -1L) {
            // ID não está em cache — busca no servidor e tenta de novo
            api.getMeuId().enqueue(new Callback<Long>() {
                @Override
                public void onResponse(Call<Long> call, Response<Long> response) {
                    if (response.isSuccessful() && response.body() != null) {
                        session.saveClienteId(response.body()); // repovoa o cache
                        inativarNoServidor(response.body());
                    } else {
                        Toast.makeText(ConfiguracoesActivity.this,
                                "Não foi possível identificar sua conta. Tente novamente.",
                                Toast.LENGTH_SHORT).show();
                    }
                }
                @Override
                public void onFailure(Call<Long> call, Throwable t) {
                    Toast.makeText(ConfiguracoesActivity.this,
                            "Erro de conexão", Toast.LENGTH_SHORT).show();
                }
            });
            return;
        }

        inativarNoServidor(clienteId);
    }

    private void setupExcluirConta() {
        findViewById(R.id.btnExcluirConta).setOnClickListener(v ->
                new AlertDialog.Builder(this, R.style.DialogTheme)
                        .setTitle("Excluir conta")
                        .setMessage("Seus dados pessoais, o diário de sintomas e os lembretes serão "
                                + "apagados. Esta ação não pode ser desfeita.\n\n"
                                + "Se quiser guardar o diário, baixe o PDF antes.")
                        .setPositiveButton("Excluir", (d, w) -> excluirConta())
                        .setNegativeButton("Cancelar", null)
                        .show()
        );
    }

    private void inativarNoServidor(Long clienteId) {
        ApiClient.getApiService(this).inativarCliente(clienteId).enqueue(new Callback<Void>() {
            @Override
            public void onResponse(Call<Void> call, Response<Void> response) {
                if (response.isSuccessful()) {
                    Toast.makeText(ConfiguracoesActivity.this,
                            "Conta excluída.", Toast.LENGTH_LONG).show();
                    fazerLogout();
                } else {
                    Toast.makeText(ConfiguracoesActivity.this,
                            ErroPadrao.mensagem(response, "Não foi possível excluir a conta. Tente de novo."),
                            Toast.LENGTH_LONG).show();
                }
            }
            @Override
            public void onFailure(Call<Void> call, Throwable t) {
                Toast.makeText(ConfiguracoesActivity.this,
                        "Erro de conexão", Toast.LENGTH_SHORT).show();
            }
        });
    }

    // ── SOBRE O APP ───────────────────────────────────────────────
    private void setupSobreApp() {
        findViewById(R.id.btnSobreApp).setOnClickListener(v ->
                new AlertDialog.Builder(this, R.style.DialogTheme)
                        .setTitle("Sobre o Asthma Space")
                        .setMessage(
                                "Versão: 3.0.0\n\n" +
                                        "Aplicativo de apoio a pacientes com asma para monitorar " +
                                        "sintomas, qualidade do ar e lembretes de medicação.\n\n" +
                                        "Desenvolvido por: Paulo Rosa, Edimário Silva e Stefanne Pardim\n" +
                                        "Contato: asthmaspace@gmail.com"
                        )
                        .setPositiveButton("Fechar", null)
                        .show()
        );
    }

    // ── LOGOUT ────────────────────────────────────────────────────
    private void setupLogout() {
        findViewById(R.id.btnLogout).setOnClickListener(v ->
                new AlertDialog.Builder(this, R.style.DialogTheme)
                        .setTitle("Sair")
                        .setMessage("Deseja sair da sua conta?")
                        .setPositiveButton("Sair", (d, w) -> fazerLogout())
                        .setNegativeButton("Cancelar", null)
                        .show()
        );
    }

    private void fazerLogout() {
        new UserSessionManager(this).logout(this);
        Intent intent = new Intent(this, LoginActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    // ── HELPERS ───────────────────────────────────────────────────
    /** Roda também ao voltar das configurações do Android, onde a permissão pode ter mudado. */
    @Override
    protected void onResume() {
        super.onResume();
        atualizarStatusNotificacoes();
    }

    private void atualizarStatusNotificacoes() {
        atualizarStatus(txtStatusNotif, KEY_NOTIFICACOES, PermissoesLembrete.CANAL_AR);
        atualizarStatus(txtStatusLembretes, KEY_LEMBRETES, PermissoesLembrete.CANAL_LEMBRETES);
    }

    private boolean bloqueadoNoAparelho(String chave, String canal) {
        return prefs.getBoolean(chave, true) && !PermissoesLembrete.notificacaoLiberada(this, canal);
    }

    private boolean abrirSeBloqueado(String chave, String canal) {
        if (!bloqueadoNoAparelho(chave, canal)) return false;
        startActivity(PermissoesLembrete.telaDeNotificacoes(this));
        return true;
    }

    private void atualizarStatus(TextView txt, String chave, String canal) {
        if (bloqueadoNoAparelho(chave, canal)) {
            txt.setText(R.string.bloqueado_no_aparelho);
            txt.setTextColor(ContextCompat.getColor(this, R.color.amarelo_aviso));
            return;
        }
        boolean ativo = prefs.getBoolean(chave, true);
        txt.setText(ativo ? "Ativado" : "Desativado");
        txt.setTextColor(ativo ? 0xFF4FC3F7 : 0xFF5A7A9F);
    }

    private void atualizarStatusTema(boolean escuro) {
        txtStatusTema.setText(escuro ? "Escuro" : "Claro");
        txtStatusTema.setTextColor(escuro ? 0xFF4FC3F7 : 0xFF5A7A9F);
    }
}