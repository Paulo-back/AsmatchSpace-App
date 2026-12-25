package br.fmu.projetoasthmaspace.Data.Repository;

import java.util.function.Consumer;
import java.util.function.Supplier;

import br.fmu.projetoasthmaspace.Core.Domain.Cliente.DadosDetalhamentoCliente;
import br.fmu.projetoasthmaspace.Core.Util.AtualizarRequest;
import br.fmu.projetoasthmaspace.Data.Service.Client.ApiService;
import br.fmu.projetoasthmaspace.Data.Service.ViaCep.ApiServiceViaCep;
import br.fmu.projetoasthmaspace.Data.Service.ViaCep.ViaCepResponse;

/** Os dados da pessoa no servidor, o nome dela guardado no aparelho e a busca de CEP. */
public class ClienteRepository {

    private final ApiService api;
    private final ApiServiceViaCep viaCep;
    private final Consumer<String> guardarNome;
    private final Chamadas chamadas;

    /**
     * @param guardarNome guarda no aparelho o nome que as outras telas mostram
     * @param sessao      devolve o token atual, ou null se ninguém estiver na conta
     */
    public ClienteRepository(ApiService api, ApiServiceViaCep viaCep, Consumer<String> guardarNome,
                             Supplier<String> sessao) {
        this.api = api;
        this.viaCep = viaCep;
        this.guardarNome = guardarNome;
        this.chamadas = new Chamadas(sessao);
    }

    public void carregar(Resultado<DadosDetalhamentoCliente> resultado) {
        chamadas.fazer(api.getMeuPerfil(), true, "Erro ao buscar dados", this::atualizarNome, resultado);
    }

    /** No pedido, null mantém o que está gravado e texto vazio apaga. */
    public void salvar(AtualizarRequest dados, Resultado<DadosDetalhamentoCliente> resultado) {
        chamadas.fazer(api.atualizarPerfil(dados), true, "Erro ao salvar alterações",
                "Falha na conexão. As alterações não foram confirmadas, tente de novo.",
                this::atualizarNome, resultado);
    }

    public void buscarCep(String cep, Resultado<ViaCepResponse> resultado) {
        chamadas.fazer(viaCep.buscarCep(cep), true, "Não foi possível buscar o CEP",
                "Não foi possível buscar o CEP. Preencha o endereço ou tente de novo.", null,
                new Resultado<ViaCepResponse>() {
                    @Override
                    public void sucesso(ViaCepResponse endereco) {
                        if (Boolean.TRUE.equals(endereco.erro)) resultado.erro("CEP não encontrado");
                        else resultado.sucesso(endereco);
                    }

                    @Override
                    public void erro(String mensagem) {
                        resultado.erro(mensagem);
                    }
                });
    }

    private void atualizarNome(DadosDetalhamentoCliente cliente) {
        String nome = cliente.getNome();
        if (nome != null && !nome.trim().isEmpty()) guardarNome.accept(nome);
    }
}
