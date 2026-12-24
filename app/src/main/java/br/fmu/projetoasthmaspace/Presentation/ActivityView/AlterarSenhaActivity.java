package br.fmu.projetoasthmaspace.Presentation.ActivityView;

import android.content.Intent;
import android.os.Bundle;
import android.text.method.HideReturnsTransformationMethod;
import android.text.method.PasswordTransformationMethod;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.Toast;

import com.google.gson.Gson;

import br.fmu.projetoasthmaspace.Core.Session.UserSessionManager;
import br.fmu.projetoasthmaspace.Core.Util.AlterarSenhaRequest;
import br.fmu.projetoasthmaspace.Core.Util.RegraDeSenha;
import br.fmu.projetoasthmaspace.Data.Service.Client.ApiClient;
import br.fmu.projetoasthmaspace.Data.Service.Client.ApiService;
import br.fmu.projetoasthmaspace.R;
import br.fmu.projetoasthmaspace.exception.ErroPadrao;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class AlterarSenhaActivity extends BaseActivity {

    private EditText etSenhaAtual, etNovaSenha, etConfirmarSenha;
    private boolean visAtual = false, visNova = false, visConfirmar = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_alterar_senha);

        etSenhaAtual     = findViewById(R.id.etSenhaAtual);
        etNovaSenha      = findViewById(R.id.etNovaSenha);
        etConfirmarSenha = findViewById(R.id.etConfirmarSenha);

        findViewById(R.id.btnVoltar).setOnClickListener(v -> finish());
        findViewById(R.id.btnCancelar).setOnClickListener(v -> finish());

        // Toggles de visibilidade
        ((ImageButton) findViewById(R.id.btnToggleSenhaAtual)).setOnClickListener(v -> {
            visAtual = !visAtual;
            etSenhaAtual.setTransformationMethod(
                    visAtual ? HideReturnsTransformationMethod.getInstance()
                            : PasswordTransformationMethod.getInstance());
            etSenhaAtual.setSelection(etSenhaAtual.length());
            ((ImageButton) v).setImageResource(
                    visAtual ? R.drawable.ic_visibility : R.drawable.ic_visibility_off);
        });

        ((ImageButton) findViewById(R.id.btnToggleNovaSenha)).setOnClickListener(v -> {
            visNova = !visNova;
            etNovaSenha.setTransformationMethod(
                    visNova ? HideReturnsTransformationMethod.getInstance()
                            : PasswordTransformationMethod.getInstance());
            etNovaSenha.setSelection(etNovaSenha.length());
            ((ImageButton) v).setImageResource(
                    visNova ? R.drawable.ic_visibility : R.drawable.ic_visibility_off);
        });

        ((ImageButton) findViewById(R.id.btnToggleConfirmarSenha)).setOnClickListener(v -> {
            visConfirmar = !visConfirmar;
            etConfirmarSenha.setTransformationMethod(
                    visConfirmar ? HideReturnsTransformationMethod.getInstance()
                            : PasswordTransformationMethod.getInstance());
            etConfirmarSenha.setSelection(etConfirmarSenha.length());
            ((ImageButton) v).setImageResource(
                    visConfirmar ? R.drawable.ic_visibility : R.drawable.ic_visibility_off);
        });

        findViewById(R.id.btnSalvarSenha).setOnClickListener(v -> validarESalvar());
    }

    private void validarESalvar() {
        // Sem trim: cadastro e login também não tiram espaços da senha
        String atual     = etSenhaAtual.getText().toString();
        String nova      = etNovaSenha.getText().toString();
        String confirmar = etConfirmarSenha.getText().toString();

        if (atual.isEmpty() || nova.isEmpty() || confirmar.isEmpty()) {
            Toast.makeText(this, "Preencha todos os campos", Toast.LENGTH_SHORT).show();
            return;
        }
        if (!nova.equals(confirmar)) {
            Toast.makeText(this, "As senhas não coincidem", Toast.LENGTH_SHORT).show();
            return;
        }
        if (RegraDeSenha.curta(nova)) {
            Toast.makeText(this, RegraDeSenha.MENSAGEM, Toast.LENGTH_SHORT).show();
            return;
        }

        Button btnSalvar = findViewById(R.id.btnSalvarSenha);
        btnSalvar.setEnabled(false);
        btnSalvar.setText("Salvando...");

        ApiClient.getApiService(this)
                .alterarSenha(new AlterarSenhaRequest(atual, nova, confirmar))
                .enqueue(new Callback<Void>() {
                    @Override
                    public void onResponse(Call<Void> call, Response<Void> response) {
                        btnSalvar.setEnabled(true);
                        btnSalvar.setText("Salvar senha");
                        if (response.isSuccessful()) {
                            Toast.makeText(AlterarSenhaActivity.this,
                                    "Senha alterada. Entre novamente.", Toast.LENGTH_LONG).show();
                            voltarParaLogin();
                        } else {
                            Toast.makeText(AlterarSenhaActivity.this,
                                    mensagemDeErro(response), Toast.LENGTH_LONG).show();
                        }
                    }

                    @Override
                    public void onFailure(Call<Void> call, Throwable t) {
                        btnSalvar.setEnabled(true);
                        btnSalvar.setText("Salvar senha");
                        Toast.makeText(AlterarSenhaActivity.this,
                                "Erro de conexão", Toast.LENGTH_SHORT).show();
                    }
                });
    }

    /** O servidor recusa o token antigo depois da troca, então a sessão termina aqui. */
    private void voltarParaLogin() {
        new UserSessionManager(this).clear(this);
        Intent intent = new Intent(this, LoginActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private String mensagemDeErro(Response<Void> response) {
        try {
            if (response.errorBody() != null) {
                ErroPadrao erro = new Gson().fromJson(response.errorBody().string(), ErroPadrao.class);
                if (erro != null && erro.mensagem != null && !erro.mensagem.isEmpty()) {
                    return erro.mensagem;
                }
            }
        } catch (Exception ignored) {
            // Resposta fora do formato esperado: usa o texto padrão
        }
        return "Erro ao alterar senha";
    }
}
