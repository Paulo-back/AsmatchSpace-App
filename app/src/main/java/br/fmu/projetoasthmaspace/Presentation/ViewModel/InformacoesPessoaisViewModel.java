package br.fmu.projetoasthmaspace.Presentation.ViewModel;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

import br.fmu.projetoasthmaspace.Core.Domain.Cliente.DadosDetalhamentoCliente;
import br.fmu.projetoasthmaspace.Core.Domain.Endereco.Endereco;
import br.fmu.projetoasthmaspace.Core.Session.UserSessionManager;
import br.fmu.projetoasthmaspace.Core.Util.AtualizarRequest;
import br.fmu.projetoasthmaspace.Core.Util.ValidadorCadastro;
import br.fmu.projetoasthmaspace.Core.Util.ValidadorDataNascimento;
import br.fmu.projetoasthmaspace.Data.Repository.ClienteRepository;
import br.fmu.projetoasthmaspace.Data.Repository.Resultado;
import br.fmu.projetoasthmaspace.Data.Service.Client.ApiClient;
import br.fmu.projetoasthmaspace.Data.Service.ViaCep.ApiViaCep;
import br.fmu.projetoasthmaspace.Data.Service.ViaCep.ViaCepResponse;

/** Estado e regras de Informações Pessoais. Guarda o que foi digitado quando o celular gira. */
public class InformacoesPessoaisViewModel extends ViewModel {

    private static final Set<CampoPerfil> ENDERECO = EnumSet.range(CampoPerfil.CEP, CampoPerfil.UF);
    private static final Set<CampoPerfil> ENDERECO_OBRIGATORIO = EnumSet.of(CampoPerfil.CEP,
            CampoPerfil.LOGRADOURO, CampoPerfil.BAIRRO, CampoPerfil.CIDADE, CampoPerfil.UF);

    private final ClienteRepository repository;

    private final MutableLiveData<EstadoInformacoesPessoais> estado = new MutableLiveData<>();
    private final MutableLiveData<AvisoDeCampo> aviso = new MutableLiveData<>();
    private final MutableLiveData<String> mensagem = new MutableLiveData<>();

    private Map<CampoPerfil, String> gravado; // null até a primeira resposta
    private Map<CampoPerfil, String> atual = new EnumMap<>(CampoPerfil.class);
    private String email = "";
    private boolean carregando = false;
    private boolean salvando = false;
    /** O CEP a que o endereço da tela já corresponde. */
    private String cepConhecido = "";
    private String cepEmBusca; // null se não há busca em andamento

    public InformacoesPessoaisViewModel(ClienteRepository repository) {
        this.repository = repository;
        publicar();
    }

    public LiveData<EstadoInformacoesPessoais> estado() {
        return estado;
    }

    /** Campo a mostrar uma vez; depois de mostrar, chamar {@link #avisoMostrado()}. */
    public LiveData<AvisoDeCampo> aviso() {
        return aviso;
    }

    public void avisoMostrado() {
        aviso.setValue(null);
    }

    /** Texto a mostrar uma vez; depois de mostrar, chamar {@link #mensagemMostrada()}. */
    public LiveData<String> mensagem() {
        return mensagem;
    }

    public void mensagemMostrada() {
        mensagem.setValue(null);
    }

    /** Só busca se ainda não houver dados, para não apagar o que a pessoa está digitando. */
    public void carregar() {
        if (carregando || gravado != null) return;
        carregando = true;
        publicar();
        repository.carregar(new Resultado<DadosDetalhamentoCliente>() {
            @Override
            public void sucesso(DadosDetalhamentoCliente cliente) {
                carregando = false;
                gravado = camposDe(cliente);
                atual = new EnumMap<>(gravado);
                email = texto(cliente.getEmail());
                cepConhecido = ValidadorCadastro.soDigitos(gravado.get(CampoPerfil.CEP));
                publicar();
            }

            @Override
            public void erro(String texto) {
                carregando = false;
                publicar();
                mensagem.setValue(texto);
            }
        });
    }

    /** A pessoa mudou um campo. Completar um CEP diferente já busca o endereço. */
    public void digitar(CampoPerfil campo, String texto) {
        if (gravado == null || texto.equals(atual.get(campo))) return;
        atual.put(campo, texto);
        publicar();
        if (campo == CampoPerfil.CEP) buscarCep();
    }

    // ── CEP ──

    private void buscarCep() {
        String cep = ValidadorCadastro.soDigitos(atual.get(CampoPerfil.CEP));
        // Uma busca anterior não vale mais, mesmo que este CEP não precise de outra
        cepEmBusca = null;
        if (cep.length() != 8 || cep.equals(cepConhecido)) return;

        cepEmBusca = cep;
        repository.buscarCep(cep, new Resultado<ViaCepResponse>() {
            @Override
            public void sucesso(ViaCepResponse endereco) {
                if (!cep.equals(cepEmBusca)) return;
                cepEmBusca = null;
                cepConhecido = cep;
                atual.put(CampoPerfil.LOGRADOURO, texto(endereco.logradouro));
                atual.put(CampoPerfil.BAIRRO, texto(endereco.bairro));
                atual.put(CampoPerfil.CIDADE, texto(endereco.localidade));
                atual.put(CampoPerfil.UF, texto(endereco.uf));
                if (!texto(endereco.complemento).isEmpty()) {
                    atual.put(CampoPerfil.COMPLEMENTO, endereco.complemento);
                }
                publicar();
                aviso.setValue(new AvisoDeCampo(CampoPerfil.NUMERO, null));
            }

            @Override
            public void erro(String texto) {
                if (!cep.equals(cepEmBusca)) return;
                cepEmBusca = null;
                mensagem.setValue(texto);
            }
        });
    }

    // ── Salvar ──

    public void salvar() {
        if (gravado == null || salvando) return;
        if (cepEmBusca != null) {
            mensagem.setValue("Buscando o endereço do CEP. Tente de novo em instantes.");
            return;
        }
        if (!mudouAlgum(EnumSet.allOf(CampoPerfil.class))) {
            mensagem.setValue("Nenhuma alteração detectada.");
            return;
        }
        AvisoDeCampo erro = conferir();
        if (erro != null) {
            aviso.setValue(erro);
            return;
        }

        Map<CampoPerfil, String> enviado = new EnumMap<>(atual);
        salvando = true;
        publicar();
        repository.salvar(pedido(), new Resultado<DadosDetalhamentoCliente>() {
            @Override
            public void sucesso(DadosDetalhamentoCliente cliente) {
                salvando = false;
                gravado = camposDe(cliente);
                // O que mudou durante o envio ainda não foi salvo e continua na tela
                for (CampoPerfil campo : CampoPerfil.values()) {
                    if (atual.get(campo).equals(enviado.get(campo))) atual.put(campo, gravado.get(campo));
                }
                publicar();
                mensagem.setValue("✓ Alterações salvas!");
            }

            @Override
            public void erro(String texto) {
                salvando = false;
                publicar();
                mensagem.setValue(texto);
            }
        });
    }

    /** Só confere o que mudou: um cadastro antigo fora das regras não impede de salvar o resto. */
    private AvisoDeCampo conferir() {
        for (CampoPerfil campo : CampoPerfil.values()) {
            String erro = mudou(campo) ? erroDe(campo) : null;
            if (erro != null) return new AvisoDeCampo(campo, erro);
        }
        return mudouAlgum(ENDERECO) ? conferirEndereco() : null;
    }

    private String erroDe(CampoPerfil campo) {
        String valor = valor(campo);
        switch (campo) {
            case NOME:
                return ValidadorCadastro.erroNome(valor);
            case CPF:
                return ValidadorCadastro.erroCpf(valor);
            case TELEFONE:
            case CONTATO_EMERGENCIA:
                return ValidadorCadastro.erroTelefone(valor);
            case SEXO:
                return valor.isEmpty() ? "Selecione um sexo." : null;
            case DATA_NASCIMENTO:
                return valor.isEmpty() ? "A data de nascimento pode ser trocada, mas não apagada."
                        : ValidadorDataNascimento.validar(valor);
            default:
                return null;
        }
    }

    /** O servidor só aceita o endereço completo. */
    private AvisoDeCampo conferirEndereco() {
        CampoPerfil falta = null;
        boolean apagouTudo = true;
        for (CampoPerfil campo : ENDERECO) {
            if (!valor(campo).isEmpty()) apagouTudo = false;
            else if (falta == null && ENDERECO_OBRIGATORIO.contains(campo)) falta = campo;
        }
        if (apagouTudo) {
            return new AvisoDeCampo(CampoPerfil.CEP, "O endereço pode ser trocado, mas não apagado.");
        }
        if (falta != null) {
            return new AvisoDeCampo(falta, "Preencha todos os campos obrigatórios do endereço");
        }
        if (ValidadorCadastro.soDigitos(valor(CampoPerfil.CEP)).length() != 8) {
            return new AvisoDeCampo(CampoPerfil.CEP, "O CEP tem 8 dígitos.");
        }
        return null;
    }

    private AtualizarRequest pedido() {
        AtualizarRequest pedido = new AtualizarRequest();
        pedido.nome = seMudou(CampoPerfil.NOME);
        pedido.cpf = numerosSeMudou(CampoPerfil.CPF);
        pedido.telefone = numerosSeMudou(CampoPerfil.TELEFONE);
        pedido.sexo = seMudou(CampoPerfil.SEXO);
        if (mudou(CampoPerfil.DATA_NASCIMENTO)) {
            String[] p = valor(CampoPerfil.DATA_NASCIMENTO).split("/");
            pedido.dataNascimento = p[2] + "-" + p[1] + "-" + p[0];
        }
        pedido.medicamentos = seMudou(CampoPerfil.MEDICAMENTOS);
        pedido.problema_respiratorio = seMudou(CampoPerfil.PROBLEMA_RESPIRATORIO);
        pedido.contatoEmergencia = numerosSeMudou(CampoPerfil.CONTATO_EMERGENCIA);
        if (mudouAlgum(ENDERECO)) {
            Endereco endereco = new Endereco();
            endereco.setCep(ValidadorCadastro.soDigitos(valor(CampoPerfil.CEP)));
            endereco.setLogradouro(valor(CampoPerfil.LOGRADOURO));
            endereco.setNumero(valor(CampoPerfil.NUMERO));
            endereco.setComplemento(valor(CampoPerfil.COMPLEMENTO));
            endereco.setBairro(valor(CampoPerfil.BAIRRO));
            endereco.setCidade(valor(CampoPerfil.CIDADE));
            endereco.setUf(valor(CampoPerfil.UF));
            pedido.endereco = endereco;
        }
        return pedido;
    }

    /** Vazio apaga; null, que mantém o gravado, fica para o que não mudou. */
    private String seMudou(CampoPerfil campo) {
        return mudou(campo) ? valor(campo) : null;
    }

    private String numerosSeMudou(CampoPerfil campo) {
        return mudou(campo) ? ValidadorCadastro.soDigitos(valor(campo)) : null;
    }

    // ── Estado ──

    private String valor(CampoPerfil campo) {
        return atual.get(campo).trim();
    }

    private boolean mudou(CampoPerfil campo) {
        return !valor(campo).equals(gravado.get(campo).trim());
    }

    private boolean mudouAlgum(Set<CampoPerfil> campos) {
        for (CampoPerfil campo : campos) if (mudou(campo)) return true;
        return false;
    }

    private static Map<CampoPerfil, String> camposDe(DadosDetalhamentoCliente cliente) {
        Endereco endereco = cliente.getEndereco() == null ? new Endereco() : cliente.getEndereco();
        Map<CampoPerfil, String> campos = new EnumMap<>(CampoPerfil.class);
        campos.put(CampoPerfil.NOME, texto(cliente.getNome()));
        campos.put(CampoPerfil.CPF, texto(cliente.getCpf()));
        campos.put(CampoPerfil.TELEFONE, texto(cliente.getTelefone()));
        campos.put(CampoPerfil.SEXO, texto(cliente.getSexo()));
        campos.put(CampoPerfil.DATA_NASCIMENTO, dataDaTela(texto(cliente.getDataNascimento())));
        campos.put(CampoPerfil.MEDICAMENTOS, texto(cliente.getMedicamentos()));
        campos.put(CampoPerfil.PROBLEMA_RESPIRATORIO, texto(cliente.getProblema_respiratorio()));
        campos.put(CampoPerfil.CONTATO_EMERGENCIA, texto(cliente.getContatoEmergencia()));
        campos.put(CampoPerfil.CEP, texto(endereco.getCep()));
        campos.put(CampoPerfil.LOGRADOURO, texto(endereco.getLogradouro()));
        campos.put(CampoPerfil.NUMERO, texto(endereco.getNumero()));
        campos.put(CampoPerfil.COMPLEMENTO, texto(endereco.getComplemento()));
        campos.put(CampoPerfil.BAIRRO, texto(endereco.getBairro()));
        campos.put(CampoPerfil.CIDADE, texto(endereco.getCidade()));
        campos.put(CampoPerfil.UF, texto(endereco.getUf()));
        return campos;
    }

    private static String dataDaTela(String data) {
        String[] p = data.split("-");
        return p.length == 3 ? p[2] + "/" + p[1] + "/" + p[0] : data;
    }

    private static String texto(String valor) {
        return valor == null ? "" : valor;
    }

    private void publicar() {
        estado.setValue(new EstadoInformacoesPessoais(carregando, !carregando && gravado == null, salvando,
                email, gravado != null && !gravado.get(CampoPerfil.CPF).trim().isEmpty(), atual));
    }

    /** Ensina o Android a criar o ViewModel com o Repository do app. */
    public static class Fabrica implements ViewModelProvider.Factory {

        private final Context app;

        public Fabrica(Context context) {
            this.app = context.getApplicationContext();
        }

        @NonNull
        @Override
        @SuppressWarnings("unchecked")
        public <T extends ViewModel> T create(@NonNull Class<T> tipo) {
            UserSessionManager sessao = new UserSessionManager(app);
            return (T) new InformacoesPessoaisViewModel(new ClienteRepository(ApiClient.getApiService(app),
                    ApiViaCep.getService(), sessao::saveNome, sessao::getToken));
        }
    }
}
