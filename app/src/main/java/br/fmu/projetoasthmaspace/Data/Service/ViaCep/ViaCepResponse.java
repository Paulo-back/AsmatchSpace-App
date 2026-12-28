package br.fmu.projetoasthmaspace.Data.Service.ViaCep;

public class ViaCepResponse {
    public String logradouro;
    public String bairro;
    public String localidade; // cidade
    public String uf;
    // O "complemento" do ViaCEP é o trecho da rua ("lado par"), não o apartamento da pessoa
    public Boolean erro;       // "true" se CEP não encontrado
}
