package br.fmu.projetoasthmaspace;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.google.gson.Gson;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import br.fmu.projetoasthmaspace.Core.Domain.Cliente.DadosDetalhamentoCliente;
import br.fmu.projetoasthmaspace.Core.Util.AtualizarRequest;
import br.fmu.projetoasthmaspace.Data.Repository.ClienteRepository;
import br.fmu.projetoasthmaspace.Data.Service.ViaCep.ViaCepResponse;
import br.fmu.projetoasthmaspace.Presentation.ViewModel.AvisoDeCampo;
import br.fmu.projetoasthmaspace.Presentation.ViewModel.CampoPerfil;
import br.fmu.projetoasthmaspace.Presentation.ViewModel.EstadoInformacoesPessoais;
import br.fmu.projetoasthmaspace.Presentation.ViewModel.InformacoesPessoaisViewModel;

/** Informações Pessoais sem a tela: ViewModel e Repository de verdade, servidor e ViaCEP falsos. */
public class InformacoesPessoaisViewModelTest {

    private static final String CARREGAR = "getMeuPerfil";
    private static final String SALVAR = "atualizarPerfil";
    private static final String CEP = "buscarCep";

    private static final String ENDERECO = "'endereco':{'cep':'01001000','logradouro':'Praça da Sé',"
            + "'numero':'10','complemento':'apto 1','bairro':'Sé','cidade':'São Paulo','uf':'SP'}";
    private static final String ANA = "{'nome':'Ana Lima','email':'ana@teste.com','telefone':'11999990000',"
            + "'cpf':'529.982.247-25','dataNascimento':'1990-05-20','sexo':'Feminino',"
            + "'medicamentos':'Aerolin','problema_respiratorio':'Asma','contatoEmergencia':'11988880000',"
            + ENDERECO + "}";

    @Rule
    public InstantTaskExecutorRule naHora = new InstantTaskExecutorRule();

    private final ServidorFalso servidor = new ServidorFalso();
    private String conta = "ana";
    private String nomeGuardado;
    private InformacoesPessoaisViewModel vm;

    @Before
    public void preparar() {
        vm = new InformacoesPessoaisViewModel(new ClienteRepository(servidor.api, servidor.viaCep,
                nome -> nomeGuardado = nome, () -> conta));
    }

    private static DadosDetalhamentoCliente cliente(String json) {
        return new Gson().fromJson(json, DadosDetalhamentoCliente.class);
    }

    private static ViaCepResponse endereco(String json) {
        return new Gson().fromJson(json, ViaCepResponse.class);
    }

    private void abrir(String json) {
        vm.carregar();
        servidor.responder(CARREGAR, cliente(json));
    }

    private EstadoInformacoesPessoais estado() {
        return vm.estado().getValue();
    }

    private String campo(CampoPerfil campo) {
        return estado().campos.get(campo);
    }

    private AtualizarRequest enviado() {
        return (AtualizarRequest) servidor.dado(SALVAR);
    }

    private void recusa(CampoPerfil campo, String trecho) {
        vm.salvar();
        assertEquals(0, servidor.abertos(SALVAR));
        AvisoDeCampo aviso = vm.aviso().getValue();
        assertEquals(campo, aviso.campo);
        assertTrue(aviso.erro, aviso.erro.contains(trecho));
        vm.avisoMostrado();
    }

    @Test
    public void mostraOsDadosEGuardaONome() {
        vm.carregar();
        assertTrue(estado().carregando);
        servidor.responder(CARREGAR, cliente(ANA));

        assertFalse(estado().carregando || estado().falhou);
        assertEquals("ana@teste.com", estado().email);
        assertEquals("20/05/1990", campo(CampoPerfil.DATA_NASCIMENTO));
        assertEquals("Praça da Sé", campo(CampoPerfil.LOGRADOURO));
        assertTrue(estado().cpfTravado);
        assertEquals("Ana Lima", nomeGuardado);
    }

    @Test
    public void cadastroIncompletoAbreComCamposVazios() {
        abrir("{'nome':'Ana','email':'ana@teste.com'}");

        assertEquals("", campo(CampoPerfil.CEP));
        assertEquals("", campo(CampoPerfil.DATA_NASCIMENTO));
        assertFalse(estado().cpfTravado);
    }

    @Test
    public void falhaAoCarregarPermiteTentarDeNovo() {
        vm.carregar();
        servidor.semRede(CARREGAR);
        assertTrue(estado().falhou);
        assertEquals("Falha de conexão!", vm.mensagem().getValue());

        vm.salvar();
        assertEquals(0, servidor.abertos(SALVAR));

        abrir(ANA);
        assertFalse(estado().falhou);
        assertEquals("Ana Lima", campo(CampoPerfil.NOME));
    }

    @Test
    public void girarMantemOQueFoiDigitado() {
        abrir(ANA);
        vm.digitar(CampoPerfil.MEDICAMENTOS, "Aerolin e Seretide");

        vm.carregar(); // a tela nova pede os dados de novo

        assertEquals(0, servidor.abertos(CARREGAR));
        assertEquals("Aerolin e Seretide", campo(CampoPerfil.MEDICAMENTOS));
    }

    @Test
    public void enviaSoOQueMudou() {
        abrir(ANA);
        vm.digitar(CampoPerfil.NOME, " Ana Souza ");
        vm.salvar();

        assertEquals("{\"nome\":\"Ana Souza\"}", new Gson().toJson(enviado()));
        assertTrue(estado().salvando);

        servidor.responder(SALVAR, cliente(ANA.replace("Ana Lima", "Ana Souza")));
        assertFalse(estado().salvando);
        assertEquals("✓ Alterações salvas!", vm.mensagem().getValue());
        assertEquals("Ana Souza", campo(CampoPerfil.NOME));
        assertEquals("Ana Souza", nomeGuardado);

        vm.salvar();
        assertEquals("Nenhuma alteração detectada.", vm.mensagem().getValue());
        assertEquals(0, servidor.abertos(SALVAR));
    }

    @Test
    public void apagarUmCampoEnviaVazio() {
        abrir(ANA);
        vm.digitar(CampoPerfil.MEDICAMENTOS, "");
        vm.digitar(CampoPerfil.PROBLEMA_RESPIRATORIO, "");
        vm.digitar(CampoPerfil.TELEFONE, "");
        vm.digitar(CampoPerfil.CONTATO_EMERGENCIA, "");
        vm.digitar(CampoPerfil.NUMERO, "");
        vm.digitar(CampoPerfil.COMPLEMENTO, "");
        vm.salvar();

        assertEquals("", enviado().medicamentos);
        assertEquals("", enviado().problema_respiratorio);
        assertEquals("", enviado().telefone);
        assertEquals("", enviado().contatoEmergencia);
        assertEquals("", enviado().endereco.numero);
        assertEquals("", enviado().endereco.complemento);
        assertEquals("01001000", enviado().endereco.cep);
    }

    @Test
    public void nomeDataEEnderecoNaoPodemSerApagados() {
        abrir(ANA);
        vm.digitar(CampoPerfil.NOME, " ");
        recusa(CampoPerfil.NOME, "Informe seu nome");
        vm.digitar(CampoPerfil.NOME, "Ana Lima");

        vm.digitar(CampoPerfil.DATA_NASCIMENTO, "");
        recusa(CampoPerfil.DATA_NASCIMENTO, "não apagada");
        vm.digitar(CampoPerfil.DATA_NASCIMENTO, "20/05/1990");

        vm.digitar(CampoPerfil.BAIRRO, "");
        recusa(CampoPerfil.BAIRRO, "obrigatórios");
        for (CampoPerfil c : new CampoPerfil[]{CampoPerfil.CEP, CampoPerfil.LOGRADOURO, CampoPerfil.NUMERO,
                CampoPerfil.COMPLEMENTO, CampoPerfil.CIDADE, CampoPerfil.UF}) vm.digitar(c, "");
        recusa(CampoPerfil.CEP, "não apagado");
    }

    @Test
    public void sexoNaoEscolhidoNaoEEnviado() {
        abrir("{'nome':'Ana'}");
        vm.digitar(CampoPerfil.MEDICAMENTOS, "Aerolin");
        vm.salvar();
        assertNull(enviado().sexo);
        servidor.responder(SALVAR, cliente("{'nome':'Ana','medicamentos':'Aerolin'}"));

        vm.digitar(CampoPerfil.SEXO, "Feminino");
        vm.salvar();
        assertEquals("Feminino", enviado().sexo);
    }

    @Test
    public void voltarOSexoParaSelecioneERecusado() {
        abrir(ANA);
        vm.digitar(CampoPerfil.SEXO, "");
        recusa(CampoPerfil.SEXO, "Selecione");
    }

    @Test
    public void confereCpfTelefonesEData() {
        abrir("{'nome':'Ana'}");
        vm.digitar(CampoPerfil.CPF, "11111111111");
        recusa(CampoPerfil.CPF, "CPF inválido");
        vm.digitar(CampoPerfil.CPF, "529.982.247-25");
        vm.digitar(CampoPerfil.TELEFONE, "99999");
        recusa(CampoPerfil.TELEFONE, "DDD");
        vm.digitar(CampoPerfil.TELEFONE, "(11) 99999-0000");
        vm.digitar(CampoPerfil.CONTATO_EMERGENCIA, "190");
        recusa(CampoPerfil.CONTATO_EMERGENCIA, "DDD");
        vm.digitar(CampoPerfil.CONTATO_EMERGENCIA, "1133330000");
        vm.digitar(CampoPerfil.DATA_NASCIMENTO, "31/02/1990");
        recusa(CampoPerfil.DATA_NASCIMENTO, "inválida");
        vm.digitar(CampoPerfil.DATA_NASCIMENTO, "28/02/1990");
        vm.salvar();

        assertEquals("52998224725", enviado().cpf);
        assertEquals("11999990000", enviado().telefone);
        assertEquals("1133330000", enviado().contatoEmergencia);
        assertEquals("1990-02-28", enviado().dataNascimento);
    }

    @Test
    public void cadastroAntigoForaDasRegrasNaoTravaORestante() {
        abrir("{'nome':'','telefone':'123','cpf':'111','dataNascimento':'1800-01-01','sexo':'Selecione'}");
        vm.digitar(CampoPerfil.MEDICAMENTOS, "Aerolin");
        vm.salvar();

        assertEquals("{\"medicamentos\":\"Aerolin\"}", new Gson().toJson(enviado()));
    }

    @Test
    public void soBuscaUmCepDiferente() {
        abrir(ANA);
        vm.digitar(CampoPerfil.CEP, "01001000");
        vm.digitar(CampoPerfil.CEP, "0100100");
        vm.digitar(CampoPerfil.CEP, "01001000");
        assertEquals(0, servidor.abertos(CEP));

        vm.digitar(CampoPerfil.CEP, "01310100");
        assertEquals("01310100", servidor.dado(CEP));
        vm.salvar();
        assertEquals("Buscando o endereço do CEP. Tente de novo em instantes.", vm.mensagem().getValue());
        assertEquals(0, servidor.abertos(SALVAR));

        servidor.responder(CEP, endereco("{'logradouro':'Avenida Paulista','bairro':'Bela Vista',"
                + "'localidade':'São Paulo','uf':'SP','complemento':'de 612 a 1510 - lado par'}"));
        assertEquals("Avenida Paulista", campo(CampoPerfil.LOGRADOURO));
        assertEquals("apto 1", campo(CampoPerfil.COMPLEMENTO));
        assertEquals(CampoPerfil.NUMERO, vm.aviso().getValue().campo);
        assertNull(vm.aviso().getValue().erro);

        vm.salvar();
        assertEquals("Avenida Paulista", enviado().endereco.logradouro);
    }

    @Test
    public void cepNaoEncontradoMantemOEndereco() {
        abrir(ANA);
        vm.digitar(CampoPerfil.CEP, "99999999");
        servidor.responder(CEP, endereco("{'erro':'true'}"));
        assertEquals("CEP não encontrado", vm.mensagem().getValue());
        assertEquals("Praça da Sé", campo(CampoPerfil.LOGRADOURO));
        assertEquals("10", campo(CampoPerfil.NUMERO));

        vm.digitar(CampoPerfil.CEP, "01310100");
        servidor.semRede(CEP);
        assertEquals("Praça da Sé", campo(CampoPerfil.LOGRADOURO));
        assertTrue(vm.mensagem().getValue().contains("Não foi possível buscar o CEP"));
    }

    @Test
    public void respostaDeUmCepAntigoEIgnorada() {
        abrir(ANA);
        vm.digitar(CampoPerfil.CEP, "01310100");
        vm.digitar(CampoPerfil.CEP, "01001000"); // voltou ao gravado
        servidor.responder(CEP, endereco("{'logradouro':'Avenida Paulista'}"));

        assertEquals("Praça da Sé", campo(CampoPerfil.LOGRADOURO));
    }

    @Test
    public void toqueDuploEnviaUmaVez() {
        abrir(ANA);
        vm.digitar(CampoPerfil.NOME, "Ana Souza");
        vm.salvar();
        vm.salvar();
        assertEquals(1, servidor.abertos(SALVAR));
    }

    @Test
    public void falhaAoSalvarMantemOTextoParaTentarDeNovo() {
        abrir(ANA);
        vm.digitar(CampoPerfil.NOME, "Ana Souza");
        vm.salvar();
        servidor.recusar(SALVAR, 409, "{\"mensagem\":\"CPF já cadastrado\"}");
        assertEquals("CPF já cadastrado", vm.mensagem().getValue());
        assertFalse(estado().salvando);

        vm.salvar();
        servidor.semRede(SALVAR);
        assertTrue(vm.mensagem().getValue().contains("não foram confirmadas"));
        assertEquals("Ana Souza", campo(CampoPerfil.NOME));

        vm.salvar();
        assertEquals("Ana Souza", enviado().nome);
        assertEquals("Ana Lima", nomeGuardado);
    }

    @Test
    public void oQueFoiDigitadoDuranteOEnvioContinua() {
        abrir(ANA);
        vm.digitar(CampoPerfil.NOME, "Ana Souza");
        vm.salvar();
        vm.digitar(CampoPerfil.MEDICAMENTOS, "Seretide");
        servidor.responder(SALVAR, cliente(ANA.replace("Ana Lima", "Ana Souza")));

        assertEquals("Seretide", campo(CampoPerfil.MEDICAMENTOS));
        vm.salvar();
        assertEquals("{\"medicamentos\":\"Seretide\"}", new Gson().toJson(enviado()));
    }

    @Test
    public void respostaDeOutraContaEIgnorada() {
        vm.carregar();
        conta = "bia";
        servidor.responder(CARREGAR, cliente(ANA));

        assertNull(nomeGuardado);
        assertEquals("", estado().email);
    }
}
