package br.fmu.projetoasthmaspace.Presentation.ActivityView;

import android.Manifest;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.BitmapDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;

import java.io.File;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;

import br.fmu.projetoasthmaspace.Core.Navegation.NavegacaoCallback;
import br.fmu.projetoasthmaspace.Core.Session.UserServiceHelper;
import br.fmu.projetoasthmaspace.Core.Domain.Cliente.DadosDetalhamentoCliente;
import br.fmu.projetoasthmaspace.Core.Session.UserSessionManager;
import br.fmu.projetoasthmaspace.Core.Util.PermissoesLembrete;
import br.fmu.projetoasthmaspace.Presentation.Fragment.DiarioSintomasFragment;
import br.fmu.projetoasthmaspace.Presentation.Fragment.EducativoFragment;
import br.fmu.projetoasthmaspace.Presentation.Fragment.LembretesFragment;
import br.fmu.projetoasthmaspace.Presentation.Fragment.PerfilFragment;
import br.fmu.projetoasthmaspace.Presentation.Fragment.TarefasFragment;
import br.fmu.projetoasthmaspace.Presentation.Fragment.TelaInicialFragment;
import br.fmu.projetoasthmaspace.R;
import br.fmu.projetoasthmaspace.Data.Service.Client.ApiClient;
import br.fmu.projetoasthmaspace.databinding.ActivityMainBinding;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class MainActivity extends AppCompatActivity implements NavegacaoCallback {

    private ActivityMainBinding binding;

    // Fragments mantidos vivos — nunca recriados ao trocar de aba
    private Fragment fragHome;
    private Fragment fragLembretes;
    private Fragment fragTarefas;
    private Fragment fragDiario;
    private Fragment fragEducativo;

    private static final String KEY_ABA_ATIVA = "aba_ativa";

    private Fragment fragAtivo;

    private static final String KEY_PERMISSOES_EXPLICADAS = "permissoes_lembrete_explicadas";
    private static final String KEY_NOTIFICACAO_PEDIDA    = "permissao_notificacao_pedida";

    private AlertDialog dialogoPermissao;

    private final ActivityResultLauncher<String> pedidoDeNotificacao = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(),
            liberada -> { if (liberada) pedirAlarmeExato(); });

    // -------------------------------------------------------------------------
    // Legado — lista estática usada em outras partes do app
    // -------------------------------------------------------------------------
    public static class Lembrete {
        public String titulo;
        public String horario;
        public Date data;
        public boolean concluida;

        public Lembrete(String titulo, String horario, Date data) {
            this.titulo   = titulo;
            this.horario  = horario;
            this.data     = data;
            this.concluida = false;
        }
    }

    public static List<Lembrete> listaDeLembretes = new ArrayList<>();

    // -------------------------------------------------------------------------
    // onCreate
    // -------------------------------------------------------------------------
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
            boolean tecladoAberto = ime.bottom > 0;

            // 1) Esconde a bottom nav enquanto o teclado está aberto — libera ~150px
            binding.bottomNavigationView.setVisibility(
                    tecladoAberto ? View.GONE : View.VISIBLE);

            v.setPadding(systemBars.left, systemBars.top, systemBars.right,
                    Math.max(systemBars.bottom, ime.bottom));

            // 2) Rola até o campo focado depois que o layout se ajustar
            if (tecladoAberto) {
                View foco = getCurrentFocus();
                if (foco != null) {
                    foco.post(() -> foco.requestRectangleOnScreen(
                            new Rect(0, 0, foco.getWidth(), foco.getHeight()), false));
                }
            }

            return WindowInsetsCompat.CONSUMED;
        });
        // Ao recriar a tela, o intent antigo volta com o extra e reabriria as notificações
        if (savedInstanceState == null) tratarIntentDeNotificacao(getIntent());


        // Validação do token
        UserSessionManager session = new UserSessionManager(this);
        String token = session.getToken();

        if (token == null || token.isEmpty()) {
            redirecionarParaLogin();
            return;
        }

        ApiClient.getApiService(this).getMeuPerfil().enqueue(new Callback<DadosDetalhamentoCliente>() {
            @Override
            public void onResponse(Call<DadosDetalhamentoCliente> call,
                                   Response<DadosDetalhamentoCliente> response) {
                // Token recusado (401) é tratado no AuthInterceptor; outros erros mantêm a sessão
                if (!response.isSuccessful()) {
                    Log.w("MainActivity", "Token não validado, resposta " + response.code());
                }
            }
            @Override
            public void onFailure(Call<DadosDetalhamentoCliente> call, Throwable t) {
                Log.w("MainActivity", "Sem conexão para validar token: " + t.getMessage());
            }
        });

        if (listaDeLembretes.isEmpty()) preencherLembretesExemplo();

        // Adiciona todos os fragments de uma vez, escondendo os que não são o inicial
        FragmentManager fm = getSupportFragmentManager();
        FragmentTransaction ft = fm.beginTransaction();
        fragHome      = restaurarOuAdicionar(ft, "HOME",      new TelaInicialFragment());
        fragLembretes = restaurarOuAdicionar(ft, "LEMBRETES", new LembretesFragment());
        fragTarefas   = restaurarOuAdicionar(ft, "TAREFAS",   new TarefasFragment());
        fragDiario    = restaurarOuAdicionar(ft, "DIARIO",    new DiarioSintomasFragment());
        fragEducativo = restaurarOuAdicionar(ft, "EDUCATIVO", new EducativoFragment());
        if (!ft.isEmpty()) ft.commit();
        getSupportFragmentManager().addOnBackStackChangedListener(() -> {
            if (getSupportFragmentManager().getBackStackEntryCount() == 0) {
                carregarFotoPerfilToolbar();
            }
        });

        Fragment abaAnterior = savedInstanceState == null ? null
                : fm.findFragmentByTag(savedInstanceState.getString(KEY_ABA_ATIVA));
        fragAtivo = abaAnterior != null ? abaAnterior : fragHome;

        // Perfil — ainda usa replace pois é uma tela separada
        binding.toolbarPerfilContainer.setOnClickListener(v -> {
            Log.d("MainActivity", "perfil clicado");
            mostrarFragmentAvulso(new PerfilFragment());
            binding.bottomNavigationView.getMenu().setGroupCheckable(0, true, false);
            for (int i = 0; i < binding.bottomNavigationView.getMenu().size(); i++) {
                binding.bottomNavigationView.getMenu().getItem(i).setChecked(false);
            }
            binding.bottomNavigationView.getMenu().setGroupCheckable(0, true, true);
        });

        binding.bottomNavigationView.setOnItemSelectedListener(item -> {
            getSupportFragmentManager().popBackStack(null,
                    FragmentManager.POP_BACK_STACK_INCLUSIVE);
            int id = item.getItemId();
            if      (id == R.id.navigation_home)      mostrarFragment(fragHome);
            else if (id == R.id.navigation_lembretes) mostrarFragment(fragLembretes);
            else if (id == R.id.navigation_tarefas)   mostrarFragment(fragTarefas);
            else if (id == R.id.navigation_diario)    mostrarFragment(fragDiario);
            else if (id == R.id.navigation_educativo) mostrarFragment(fragEducativo);
            return true;
        });
    }
    @Override
    protected void onResume() {
        super.onResume();
        carregarFotoPerfilToolbar();
        carregarNomeUsuario(); // pode ter mudado em Informações Pessoais
    }


    private void carregarFotoPerfilToolbar() {
        String path = new UserSessionManager(this).getFotoPath();
        if (path == null) return;

        File arquivo = new File(path);
        if (!arquivo.exists()) return;

        try {
            InputStream is = getContentResolver().openInputStream(Uri.fromFile(arquivo));
            Bitmap original = BitmapFactory.decodeStream(is);

            // Remove o tint corretamente (ImageViewCompat em vez de setColorFilter)
            androidx.core.widget.ImageViewCompat.setImageTintList(
                    binding.toolbarPerfilIcon, null
            );

            binding.toolbarPerfilIcon.setImageDrawable(
                    new BitmapDrawable(getResources(), recortarCirculo(original))
            );
        } catch (Exception e) {
            Log.e("MainActivity", "Erro ao carregar foto toolbar: " + e.getMessage());
        }
    }

    // Chamado quando o app já está aberto e chega uma nova notificação
    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        tratarIntentDeNotificacao(intent);
    }

    // ✅ Lê o extra e abre NotificacoesActivity se necessário
    private void tratarIntentDeNotificacao(Intent intent) {
        if (intent != null && intent.getBooleanExtra("ABRIR_NOTIFICACOES", false)) {
            intent.removeExtra("ABRIR_NOTIFICACOES"); // evita reabrir no onResume
            startActivity(new Intent(this, NotificacoesActivity.class));
        }
    }

    private Bitmap recortarCirculo(Bitmap bitmap) {
        int tamanho = Math.min(bitmap.getWidth(), bitmap.getHeight());
        Bitmap saida = Bitmap.createBitmap(tamanho, tamanho, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(saida);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setShader(new BitmapShader(
                Bitmap.createScaledBitmap(bitmap, tamanho, tamanho, true),
                Shader.TileMode.CLAMP, Shader.TileMode.CLAMP
        ));
        canvas.drawCircle(tamanho / 2f, tamanho / 2f, tamanho / 2f, paint);
        return saida;
    }


    // -------------------------------------------------------------------------
    // Navegação
    // -------------------------------------------------------------------------

    /** Ao recriar a tela (giro, tema, volta do segundo plano), o Android já restaurou as abas. */
    private Fragment restaurarOuAdicionar(FragmentTransaction ft, String tag, Fragment nova) {
        Fragment restaurada = getSupportFragmentManager().findFragmentByTag(tag);
        if (restaurada != null) return restaurada;
        ft.add(R.id.frameLayout, nova, tag);
        if (!"HOME".equals(tag)) ft.hide(nova);
        return nova;
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        if (fragAtivo != null) outState.putString(KEY_ABA_ATIVA, fragAtivo.getTag());
    }

    /** Troca entre os fragments fixos usando show/hide — sem recriar. */
    private void mostrarFragment(Fragment alvo) {
        if (alvo == fragAtivo) return;
        getSupportFragmentManager()
                .beginTransaction()
                .hide(fragAtivo)
                .show(alvo)
                .commit();
        fragAtivo = alvo;
    }

    /** Para telas avulsas (Perfil) que ainda usam replace. */
    private void mostrarFragmentAvulso(Fragment fragment) {
        getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.frameLayout, fragment)
                .addToBackStack(null)
                .commit();
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private void carregarNomeUsuario() {
        UserSessionManager session = new UserSessionManager(this);
        String nomeCompleto = session.getNome();
        String token = session.getToken();

        if (nomeCompleto != null && !nomeCompleto.trim().isEmpty()) {
            String primeiroNome = nomeCompleto.split(" ")[0];
            binding.toolbarUserName.setText("Olá, " + primeiroNome);
            binding.toolbarUserName.setVisibility(View.VISIBLE);
        } else if (token != null) {
            UserServiceHelper.buscarNomeUsuario(this, new UserServiceHelper.NomeCallback() {
                @Override
                public void onSuccess(String nome) {
                    session.saveNome(nome);
                    runOnUiThread(() -> {
                        String primeiroNome = nome.split(" ")[0];
                        binding.toolbarUserName.setText("Olá, " + primeiroNome);
                        binding.toolbarUserName.setVisibility(View.VISIBLE);
                    });
                }
                @Override
                public void onError(String erro) {
                    Log.e("MainActivity", "buscarNome onError: " + erro);
                    runOnUiThread(() -> binding.toolbarUserName.setVisibility(View.GONE));
                }
            });
        }
    }

    private void preencherLembretesExemplo() {
        Date hoje = new Date();
        listaDeLembretes.add(new Lembrete("Usar Inalador Preventivo", "08:00", hoje));
        listaDeLembretes.add(new Lembrete("Medir pico de fluxo",      "08:15", hoje));
        listaDeLembretes.add(new Lembrete("Tomar antialérgico",        "12:00", hoje));
        listaDeLembretes.add(new Lembrete("Usar Inalador Preventivo",  "20:00", hoje));

        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.DAY_OF_YEAR, -1);
        Date ontem = cal.getTime();

        Lembrete l1 = new Lembrete("Tomar Comprimido",         "22:00", ontem); l1.concluida = true;
        Lembrete l2 = new Lembrete("Usar Inalador de Alívio",  "15:30", ontem); l2.concluida = true;
        listaDeLembretes.add(l1);
        listaDeLembretes.add(l2);
    }

    private void redirecionarParaLogin() {
        Intent intent = new Intent(this, LoginActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    // -------------------------------------------------------------------------
    // Permissões dos lembretes
    // -------------------------------------------------------------------------

    /** Explica e pede uma única vez. Depois disso, o aviso na aba Lembretes assume. */
    public void explicarPermissoesDeLembrete() {
        SharedPreferences config = getSharedPreferences("CONFIG", MODE_PRIVATE);
        boolean tudoLiberado = PermissoesLembrete.notificacaoLiberada(this, PermissoesLembrete.CANAL_LEMBRETES)
                && PermissoesLembrete.alarmeExatoLiberado(this);
        if (tudoLiberado || config.getBoolean(KEY_PERMISSOES_EXPLICADAS, false)
                || isFinishing() || dialogoPermissao != null) return;

        dialogoPermissao = new AlertDialog.Builder(this, R.style.DialogTheme)
                .setTitle(R.string.permissao_lembrete_titulo)
                .setMessage(R.string.permissao_lembrete_texto)
                .setPositiveButton(R.string.ativar, (d, w) -> ativarPermissoesDeLembrete())
                .setNegativeButton(R.string.agora_nao, null)
                .setOnDismissListener(d -> {
                    // Fechar por rotação ou saída da tela não conta como resposta
                    if (!isChangingConfigurations() && !isFinishing()) {
                        config.edit().putBoolean(KEY_PERMISSOES_EXPLICADAS, true).apply();
                    }
                })
                .show();
    }

    /** Leva à próxima permissão que falta: primeiro a notificação, depois o alarme exato. */
    public void ativarPermissoesDeLembrete() {
        if (PermissoesLembrete.notificacaoLiberada(this, PermissoesLembrete.CANAL_LEMBRETES)) {
            pedirAlarmeExato();
            return;
        }

        SharedPreferences config = getSharedPreferences("CONFIG", MODE_PRIVATE);
        boolean faltaPermissao = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED;
        // Depois de duas recusas o Android não mostra mais a pergunta: só resta a tela de configurações
        boolean podePerguntar = faltaPermissao
                && (!config.getBoolean(KEY_NOTIFICACAO_PEDIDA, false)
                || shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS));

        if (podePerguntar) {
            config.edit().putBoolean(KEY_NOTIFICACAO_PEDIDA, true).apply();
            pedidoDeNotificacao.launch(Manifest.permission.POST_NOTIFICATIONS);
        } else {
            startActivity(PermissoesLembrete.telaDeNotificacoes(this));
        }
    }

    private void pedirAlarmeExato() {
        if (PermissoesLembrete.alarmeExatoLiberado(this) || isFinishing()) return;

        dialogoPermissao = new AlertDialog.Builder(this, R.style.DialogTheme)
                .setTitle(R.string.permissao_alarme_titulo)
                .setMessage(R.string.permissao_alarme_texto)
                .setPositiveButton(R.string.abrir_configuracao, (d, w) ->
                        startActivity(PermissoesLembrete.telaDeAlarmeExato(this)))
                .setNegativeButton(R.string.agora_nao, null)
                .show();
    }

    @Override
    protected void onDestroy() {
        if (dialogoPermissao != null) dialogoPermissao.dismiss();
        super.onDestroy();
    }

    @Override
    public void navegarParaEducativo() {
        mostrarFragment(fragEducativo);
        binding.bottomNavigationView.setSelectedItemId(R.id.navigation_educativo);
    }

    @Override
    public void navegarParaDiario() {
        binding.bottomNavigationView.setSelectedItemId(R.id.navigation_diario);
    }
}
