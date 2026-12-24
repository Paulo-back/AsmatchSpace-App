package br.fmu.projetoasthmaspace;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import br.fmu.projetoasthmaspace.Core.Util.ValidadorCadastro;

public class ValidadorCadastroTest {

    @Test
    public void nomeEEmailSaoObrigatorios() {
        assertNotNull(ValidadorCadastro.erroNome("   "));
        assertNull(ValidadorCadastro.erroNome("Ana"));
        assertNotNull(ValidadorCadastro.erroEmail(" "));
    }

    @Test
    public void emailPrecisaTerFormatoValido() {
        for (String certo : new String[]{"ana@example.com", " ana@example.com ", "a.b+c@sub.example.com.br"})
            assertNull(certo, ValidadorCadastro.erroEmail(certo));
        for (String errado : new String[]{"ana", "ana@", "@example.com", "ana@example", "ana @example.com",
                "ana@example..com", "ana@example.", "a@b@example.com"})
            assertNotNull(errado, ValidadorCadastro.erroEmail(errado));
    }

    @Test
    public void telefoneAceitaPontuacaoEVazio() {
        for (String certo : new String[]{"", "(11) 98765-4321", "1134567890"})
            assertNull(certo, ValidadorCadastro.erroTelefone(certo));
        for (String errado : new String[]{"98765-4321", "+55 11 98765-4321", "()"})
            assertNotNull(errado, ValidadorCadastro.erroTelefone(errado));
        assertEquals("11987654321", ValidadorCadastro.soDigitos("(11) 98765-4321"));
    }

    @Test
    public void cpfAceitaPontuacaoEVazio() {
        assertNull(ValidadorCadastro.erroCpf(""));
        assertNull(ValidadorCadastro.erroCpf("123.456.789-09"));
        assertNull(ValidadorCadastro.erroCpf("52998224725"));
        assertNotNull(ValidadorCadastro.erroCpf("123456789"));
    }

    @Test
    public void cpfConfereOsDigitosVerificadores() {
        for (String errado : new String[]{"111.111.111-11", "529.982.247-24", "529.982.247-15"})
            assertNotNull(errado, ValidadorCadastro.erroCpf(errado));
    }
}
