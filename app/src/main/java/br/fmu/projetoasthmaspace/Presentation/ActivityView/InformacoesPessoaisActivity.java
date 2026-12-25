package br.fmu.projetoasthmaspace.Presentation.ActivityView;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.drawable.BitmapDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.View;
import android.widget.AdapterView;
import android.widget.EditText;
import android.widget.Toast;

import androidx.lifecycle.ViewModelProvider;

import com.facebook.shimmer.ShimmerFrameLayout;

import java.io.File;
import java.io.InputStream;
import java.util.EnumMap;
import java.util.Map;

import br.fmu.projetoasthmaspace.Core.Session.UserSessionManager;
import br.fmu.projetoasthmaspace.Presentation.ViewModel.AvisoDeCampo;
import br.fmu.projetoasthmaspace.Presentation.ViewModel.CampoPerfil;
import br.fmu.projetoasthmaspace.Presentation.ViewModel.EstadoInformacoesPessoais;
import br.fmu.projetoasthmaspace.Presentation.ViewModel.InformacoesPessoaisViewModel;
import br.fmu.projetoasthmaspace.R;
import br.fmu.projetoasthmaspace.databinding.ActivityInformacoesPessoaisBinding;

/** Mostra os dados da pessoa e repassa o que ela digita. As regras ficam no ViewModel. */
public class InformacoesPessoaisActivity extends BaseActivity {

    private ActivityInformacoesPessoaisBinding binding;
    private InformacoesPessoaisViewModel viewModel;
    private ShimmerFrameLayout shimmerLayout;

    /** Todos os campos de texto; o sexo é uma lista e fica à parte. */
    private final Map<CampoPerfil, EditText> textos = new EnumMap<>(CampoPerfil.class);
    private String[] opcoesSexo;
    private int sexoMostrado = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityInformacoesPessoaisBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        shimmerLayout = (ShimmerFrameLayout) binding.skeletonStub.inflate();

        viewModel = new ViewModelProvider(this, new InformacoesPessoaisViewModel.Fabrica(this))
                .get(InformacoesPessoaisViewModel.class);

        carregarFotoPerfil();
        configurarMascaraData();
        configurarTextos();
        configurarSexo();

        binding.btnVoltar.setOnClickListener(v -> finish());
        binding.btnSalvar.setOnClickListener(v -> viewModel.salvar());
        binding.btnTentarDeNovo.setOnClickListener(v -> viewModel.carregar());

        viewModel.estado().observe(this, this::desenhar);
        viewModel.aviso().observe(this, aviso -> {
            if (aviso == null) return;
            viewModel.avisoMostrado();
            mostrarAviso(aviso);
        });
        viewModel.mensagem().observe(this, mensagem -> {
            if (mensagem == null) return;
            viewModel.mensagemMostrada();
            Toast.makeText(this, mensagem, Toast.LENGTH_LONG).show();
        });
        viewModel.carregar();
    }

    private void configurarTextos() {
        textos.put(CampoPerfil.NOME, binding.edtNome);
        textos.put(CampoPerfil.CPF, binding.edtCPF);
        textos.put(CampoPerfil.TELEFONE, binding.edtTelefone);
        textos.put(CampoPerfil.DATA_NASCIMENTO, binding.edtDataNascimento);
        textos.put(CampoPerfil.MEDICAMENTOS, binding.edtMedicamentos);
        textos.put(CampoPerfil.PROBLEMA_RESPIRATORIO, binding.edtProblemaResp);
        textos.put(CampoPerfil.CONTATO_EMERGENCIA, binding.edtEmergencia);
        textos.put(CampoPerfil.CEP, binding.edtCEP);
        textos.put(CampoPerfil.LOGRADOURO, binding.edtLogradouro);
        textos.put(CampoPerfil.NUMERO, binding.edtNumero);
        textos.put(CampoPerfil.COMPLEMENTO, binding.edtComplemento);
        textos.put(CampoPerfil.BAIRRO, binding.edtBairro);
        textos.put(CampoPerfil.CIDADE, binding.edtCidade);
        textos.put(CampoPerfil.UF, binding.edtUF);

        textos.forEach((campo, texto) -> {
            // Quem lembra o que foi digitado é o ViewModel; restaurado à parte, o texto podia ser antigo
            texto.setSaveEnabled(false);
            texto.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) {}
                @Override public void onTextChanged(CharSequence s, int st, int b, int c) {}
                @Override
                public void afterTextChanged(Editable s) {
                    // A máscara da data pode ter trocado o texto depois deste aviso
                    viewModel.digitar(campo, texto.getText().toString());
                }
            });
        });
    }

    private void configurarSexo() {
        opcoesSexo = getResources().getStringArray(R.array.spinner_sexo);
        binding.spinnerSexo.setSaveEnabled(false);
        binding.spinnerSexo.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int posicao, long id) {
                if (posicao == sexoMostrado) return; // o próprio desenho da tela, não uma escolha
                sexoMostrado = posicao;
                // A posição 0 é "Selecione"
                viewModel.digitar(CampoPerfil.SEXO, posicao == 0 ? "" : opcoesSexo[posicao]);
            }

            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });
    }

    private void desenhar(EstadoInformacoesPessoais estado) {
        boolean pronto = !estado.carregando && !estado.falhou;
        binding.scrollSkeleton.setVisibility(estado.carregando ? View.VISIBLE : View.GONE);
        if (estado.carregando) shimmerLayout.startShimmer();
        else shimmerLayout.stopShimmer();
        binding.layoutFalha.setVisibility(estado.falhou ? View.VISIBLE : View.GONE);
        binding.scrollFormulario.setVisibility(pronto ? View.VISIBLE : View.GONE);

        binding.btnSalvar.setEnabled(pronto && !estado.salvando);
        binding.btnSalvar.setAlpha(binding.btnSalvar.isEnabled() ? 1f : 0.4f); // a cor do botão não muda sozinha
        binding.btnSalvar.setText(estado.salvando ? "Salvando..." : "Salvar Alterações");
        if (!pronto) return;

        binding.txtEmail.setText(estado.email);
        textos.forEach((campo, texto) -> {
            String valor = estado.campos.get(campo);
            if (!texto.getText().toString().equals(valor)) texto.setText(valor);
        });
        sexoMostrado = posicaoDoSexo(estado.campos.get(CampoPerfil.SEXO));
        binding.spinnerSexo.setSelection(sexoMostrado);

        binding.edtCPF.setEnabled(!estado.cpfTravado);
        binding.edtCPF.setTextColor(estado.cpfTravado ? 0xFF8EADD4 : getColor(android.R.color.white));
    }

    private int posicaoDoSexo(String sexo) {
        for (int i = 1; i < opcoesSexo.length; i++) {
            if (opcoesSexo[i].equalsIgnoreCase(sexo)) return i;
        }
        return 0;
    }

    private void mostrarAviso(AvisoDeCampo aviso) {
        EditText texto = textos.get(aviso.campo);
        if (texto != null) {
            texto.requestFocus();
            if (aviso.erro != null) texto.setError(aviso.erro);
        }
        if (aviso.erro != null) Toast.makeText(this, aviso.erro, Toast.LENGTH_LONG).show();
    }

    private void configurarMascaraData() {
        binding.edtDataNascimento.addTextChangedListener(new TextWatcher() {
            private boolean isUpdating = false;
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) {}
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) {}
            @Override
            public void afterTextChanged(Editable s) {
                if (isUpdating) return;
                String digits = s.toString().replaceAll("[^0-9]", "");
                StringBuilder formatted = new StringBuilder();
                for (int i = 0; i < digits.length() && i < 8; i++) {
                    if (i == 2 || i == 4) formatted.append("/");
                    formatted.append(digits.charAt(i));
                }
                isUpdating = true;
                binding.edtDataNascimento.setText(formatted.toString());
                binding.edtDataNascimento.setSelection(formatted.length());
                isUpdating = false;
            }
        });
    }

    private void carregarFotoPerfil() {
        String path = new UserSessionManager(this).getFotoPath();
        if (path == null) return;

        File arquivo = new File(path);
        if (!arquivo.exists()) return;

        try {
            InputStream is = getContentResolver().openInputStream(Uri.fromFile(arquivo));
            Bitmap original = BitmapFactory.decodeStream(is);
            binding.imgPerfil.setImageDrawable(
                    new BitmapDrawable(getResources(), recortarCirculo(original))
            );
        } catch (Exception e) {
            Log.e("INFO_PESSOAIS", "Erro ao carregar foto: " + e.getMessage());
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
}
