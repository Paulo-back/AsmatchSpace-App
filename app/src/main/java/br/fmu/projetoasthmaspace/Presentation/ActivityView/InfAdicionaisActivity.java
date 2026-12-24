package br.fmu.projetoasthmaspace.Presentation.ActivityView;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;

import com.google.gson.Gson;

import java.util.ArrayList;
import java.util.List;

import br.fmu.projetoasthmaspace.Core.Util.ValidadorCadastro;
import br.fmu.projetoasthmaspace.Data.Service.ViaCep.ApiViaCep;
import br.fmu.projetoasthmaspace.Core.Domain.Cliente.DadosCadastroCliente;
import br.fmu.projetoasthmaspace.Core.Domain.Cliente.DadosDetalhamentoCliente;
import br.fmu.projetoasthmaspace.Core.Domain.Endereco.DadosEndereco;
import br.fmu.projetoasthmaspace.Core.Domain.Log.LoginRequest;
import br.fmu.projetoasthmaspace.Core.Domain.Log.TokenResponse;
import br.fmu.projetoasthmaspace.Core.Session.UserSessionManager;
import br.fmu.projetoasthmaspace.Data.Service.Client.ApiClient;
import br.fmu.projetoasthmaspace.Data.Service.Client.ApiService;
import br.fmu.projetoasthmaspace.Data.Service.ViaCep.ViaCepResponse;
import br.fmu.projetoasthmaspace.databinding.ActivityInfAdicionaisBinding;
import br.fmu.projetoasthmaspace.exception.ErroPadrao;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class InfAdicionaisActivity extends BaseActivity  {

    private ActivityInfAdicionaisBinding binding;

    private String nomeUsuario;
    private String email;
    private String cpf;
    private String telefone;
    private String dataNascimento;
    private String sexo;
    private String senha;

    private ApiService api;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        binding = ActivityInfAdicionaisBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        binding.btnVoltar.setOnClickListener(v -> finish());

        nomeUsuario = getIntent().getStringExtra("USER_NAME");
        email       = getIntent().getStringExtra("email");
        cpf         = getIntent().getStringExtra("cpf");
        telefone    = getIntent().getStringExtra("telefone");
        dataNascimento       = getIntent().getStringExtra("dataNascimento");
        sexo        = getIntent().getStringExtra("sexo");
        senha       = getIntent().getStringExtra("senha");

        binding.btnConcluir.setOnClickListener(v -> enviarCadastro());

        //  Mostra/esconde campo "Outros" conforme checkbox
        binding.checkOutros.setOnCheckedChangeListener((buttonView, isChecked) -> {
            binding.editTextOutrosRespiratorios.setVisibility(isChecked ? View.VISIBLE : View.GONE);
            if (!isChecked) binding.editTextOutrosRespiratorios.setText("");
        });

        // Busca CEP automaticamente ao sair do campo
        binding.editTextCep.setOnFocusChangeListener((v, hasFocus) -> {
            if (!hasFocus) {
                String cep = binding.editTextCep.getText().toString().trim();
                if (cep.matches("\\d{8}")) {
                    buscarCep(cep);
                }
            }
        });
    }

    //  Coleta checkboxes e concatena numa string para o backend
    private String coletarProblemasRespiratorios() {
        List<String> selecionados = new ArrayList<>();

        if (binding.checkAsma.isChecked())      selecionados.add("Asma");
        if (binding.checkRinite.isChecked())    selecionados.add("Rinite");
        if (binding.checkBronquite.isChecked()) selecionados.add("Bronquite");
        if (binding.checkDpoc.isChecked())      selecionados.add("DPOC");

        if (binding.checkOutros.isChecked()) {
            String descricao = binding.editTextOutrosRespiratorios.getText().toString().trim();
            if (!descricao.isEmpty()) {
                selecionados.add("Outros: " + descricao);
            }
        }

        return String.join(", ", selecionados); // ex: "Asma, Rinite, Outros: sinusite"
    }

    private void buscarCep(String cep) {
        ApiViaCep.getService().buscarCep(cep).enqueue(new Callback<ViaCepResponse>() {
            @Override
            public void onResponse(Call<ViaCepResponse> call, Response<ViaCepResponse> response) {


                if (!response.isSuccessful() || response.body() == null) {
                    Toast.makeText(InfAdicionaisActivity.this,
                            "CEP inválido ou não encontrado", Toast.LENGTH_SHORT).show();
                    limparCamposCep();
                    return;
                }

                ViaCepResponse dados = response.body();
                Log.d("VIA_CEP", "erro field: " + dados.erro);

                if (Boolean.TRUE.equals(dados.erro)) {
                    Toast.makeText(InfAdicionaisActivity.this,
                            "CEP não encontrado", Toast.LENGTH_SHORT).show();
                    limparCamposCep();
                    return;
                }

                binding.editTextLogradouro.setText(dados.logradouro);
                binding.editTextBairro.setText(dados.bairro);
                binding.editTextCidade.setText(dados.localidade);
                binding.editTextEstado.setText(dados.uf);

                if (dados.complemento != null && !dados.complemento.isEmpty()) {
                    binding.editTextComplemento.setText(dados.complemento);
                }

                binding.editTextNumero.requestFocus();
            }

            @Override
            public void onFailure(Call<ViaCepResponse> call, Throwable t) {
                Toast.makeText(InfAdicionaisActivity.this,
                        "Erro ao buscar CEP. Verifique sua conexão.", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void limparCamposCep() {
        binding.editTextLogradouro.setText("");
        binding.editTextBairro.setText("");
        binding.editTextCidade.setText("");
        binding.editTextEstado.setText("");
        binding.editTextNumero.setText("");
        binding.editTextComplemento.setText("");
    }

    private void enviarCadastro() {
        String contato = binding.editTextContatoEmerg.getText().toString();
        String erroContato = ValidadorCadastro.erroTelefone(contato);
        if (erroContato != null) {
            binding.editTextContatoEmerg.setError(erroContato);
            binding.editTextContatoEmerg.requestFocus();
            Toast.makeText(this, erroContato, Toast.LENGTH_SHORT).show();
            return;
        }

        // Evita enviar duas vezes; volta a ser liberado se o cadastro falhar
        binding.btnConcluir.setEnabled(false);

        DadosEndereco endereco = new DadosEndereco(
                binding.editTextLogradouro.getText().toString(),
                binding.editTextBairro.getText().toString(),
                binding.editTextCep.getText().toString(),
                binding.editTextComplemento.getText().toString(),
                binding.editTextNumero.getText().toString(),
                binding.editTextEstado.getText().toString(),
                binding.editTextCidade.getText().toString()
        );

        DadosCadastroCliente dados = new DadosCadastroCliente(
                nomeUsuario,
                email,
                telefone,
                cpf == null || cpf.trim().isEmpty() ? null : cpf,
                senha,
                dataNascimento,
                sexo,
                endereco,
                coletarProblemasRespiratorios(),
                binding.editTextMedicamentos.getText().toString(),
                ValidadorCadastro.soDigitos(contato)
        );

        api = ApiClient.getApiService(getApplicationContext());

        api.cadastrarCliente(dados).enqueue(new Callback<DadosDetalhamentoCliente>() {
            @Override
            public void onResponse(Call<DadosDetalhamentoCliente> call,
                                   Response<DadosDetalhamentoCliente> response) {
                if (response.isSuccessful() && response.body() != null) {
                    DadosDetalhamentoCliente usuarioCriado = response.body();
                    UserSessionManager session = new UserSessionManager(InfAdicionaisActivity.this);
                    session.saveNome(usuarioCriado.getNome());
                    fazerLoginAutomatico(session, email, senha);
                } else {
                    binding.btnConcluir.setEnabled(true);
                    // Em erro interno o servidor não manda "mensagem"
                    String mensagem = null;
                    try {
                        mensagem = new Gson().fromJson(response.errorBody().string(), ErroPadrao.class).mensagem;
                    } catch (Exception e) {
                        Log.w("CADASTRO", "Resposta de erro ilegível: " + response.code());
                    }
                    Toast.makeText(InfAdicionaisActivity.this,
                            mensagem != null ? mensagem : "Não foi possível concluir o cadastro. Tente de novo.",
                            Toast.LENGTH_LONG).show();
                }
            }

            @Override
            public void onFailure(Call<DadosDetalhamentoCliente> call, Throwable t) {
                binding.btnConcluir.setEnabled(true);
                Toast.makeText(InfAdicionaisActivity.this,
                        "Falha de conexão. Tente de novo.",
                        Toast.LENGTH_LONG).show();
            }
        });
    }

    private void fazerLoginAutomatico(UserSessionManager session, String email, String senha) {
        LoginRequest loginRequest = new LoginRequest(email, senha);

        api.login(loginRequest).enqueue(new Callback<TokenResponse>() {
            @Override
            public void onResponse(Call<TokenResponse> call, Response<TokenResponse> response) {
                if (response.isSuccessful() && response.body() != null) {
                    session.saveToken(response.body().token);
                    Toast.makeText(InfAdicionaisActivity.this,
                            "Cadastro realizado!", Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(InfAdicionaisActivity.this,
                            "Cadastro realizado! Faça login para continuar.",
                            Toast.LENGTH_LONG).show();
                }

                Intent intent = new Intent(InfAdicionaisActivity.this, MainActivity.class);
                intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(intent);
            }

            @Override
            public void onFailure(Call<TokenResponse> call, Throwable t) {
                Toast.makeText(InfAdicionaisActivity.this,
                        "Cadastro realizado! Faça login para continuar.",
                        Toast.LENGTH_LONG).show();

                Intent intent = new Intent(InfAdicionaisActivity.this, MainActivity.class);
                intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(intent);
            }
        });
    }
}