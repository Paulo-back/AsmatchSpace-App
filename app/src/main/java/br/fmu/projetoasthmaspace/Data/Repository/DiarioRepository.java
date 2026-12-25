package br.fmu.projetoasthmaspace.Data.Repository;

import java.util.function.Supplier;

import br.fmu.projetoasthmaspace.Core.Domain.Diario.DiarioRequest;
import br.fmu.projetoasthmaspace.Core.Domain.Diario.DiarioResponse;
import br.fmu.projetoasthmaspace.Core.Domain.Diario.HistoricoDiario;
import br.fmu.projetoasthmaspace.Core.Util.PaginaResponse;
import br.fmu.projetoasthmaspace.Data.Service.Client.ApiService;
import okhttp3.ResponseBody;

/** O diário de sintomas no servidor e o PDF dele no aparelho. */
public class DiarioRepository {

    private final ApiService api;
    private final ArquivosPdf arquivos;
    private final Chamadas chamadas;

    /** @param sessao devolve o token atual, ou null se ninguém estiver na conta */
    public DiarioRepository(ApiService api, ArquivosPdf arquivos, Supplier<String> sessao) {
        this.api = api;
        this.arquivos = arquivos;
        this.chamadas = new Chamadas(sessao);
    }

    public void listar(int pagina, Resultado<PaginaResponse<DiarioResponse>> resultado) {
        chamadas.fazer(api.listarDiario(pagina, HistoricoDiario.TAMANHO_PAGINA), true,
                "Erro ao carregar o diário", null, resultado);
    }

    public void registrar(DiarioRequest dados, Resultado<Void> resultado) {
        // Sem resposta, o servidor pode ter gravado: a pessoa precisa saber que falta confirmar
        chamadas.fazer(api.registrarSintoma(dados), false, "Não foi possível salvar o sintoma",
                "Falha na conexão. O sintoma não foi confirmado, tente de novo.", null, resultado);
    }

    public void atualizar(long id, DiarioRequest dados, Resultado<DiarioResponse> resultado) {
        chamadas.fazer(api.atualizarDiario(id, dados), true, "Não foi possível salvar a anotação",
                null, resultado);
    }

    public void excluir(long id, Resultado<Void> resultado) {
        chamadas.fazer(api.deletarDiario(id), false, "Falha ao excluir anotação", null, resultado);
    }

    /** Baixa e guarda no aparelho. */
    public void baixarPdf(int meses, String nome, Resultado<ArquivosPdf.Salvo> resultado) {
        chamadas.fazer(api.gerarPdfDiario(meses), false, "Não foi possível baixar o PDF", null,
                new Resultado<ResponseBody>() {
                    @Override
                    public void sucesso(ResponseBody corpo) {
                        if (corpo == null) { // 204: o servidor não tem registros no período
                            resultado.erro("Não há registros neste período.");
                            return;
                        }
                        ArquivosPdf.Salvo salvo;
                        try {
                            salvo = arquivos.salvar(nome, corpo.bytes());
                        } catch (Exception e) {
                            resultado.erro("Não foi possível salvar o PDF no aparelho.");
                            return;
                        }
                        resultado.sucesso(salvo);
                    }

                    @Override
                    public void erro(String mensagem) {
                        resultado.erro(mensagem);
                    }
                });
    }
}
