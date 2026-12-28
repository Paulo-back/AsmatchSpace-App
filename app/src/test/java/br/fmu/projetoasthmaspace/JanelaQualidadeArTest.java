package br.fmu.projetoasthmaspace;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Calendar;
import java.util.TimeZone;

import br.fmu.projetoasthmaspace.Core.Util.JanelaQualidadeAr;

public class JanelaQualidadeArTest {

    private static long em(int mes, int dia, int hora, int minuto) {
        Calendar c = Calendar.getInstance(TimeZone.getTimeZone("America/Sao_Paulo"));
        c.clear();
        c.set(2026, mes, dia, hora, minuto);
        return c.getTimeInMillis();
    }

    private static long em(int hora, int minuto) {
        return em(Calendar.MARCH, 10, hora, minuto);
    }

    @Test
    public void permiteDasSeteAteAntesDasVinteETres() {
        assertFalse(JanelaQualidadeAr.permitida(em(6, 59)));
        assertTrue(JanelaQualidadeAr.permitida(em(7, 0)));
        assertTrue(JanelaQualidadeAr.permitida(em(22, 0)));
        assertTrue(JanelaQualidadeAr.permitida(em(22, 59)));
        assertFalse(JanelaQualidadeAr.permitida(em(23, 0)));
        assertFalse(JanelaQualidadeAr.permitida(em(0, 0)));
    }

    @Test
    public void todoHorarioAgendadoEPermitido() {
        long agora = em(0, 0);
        for (int hora : new int[]{7, 10, 13, 16, 19, 22}) {
            long proxima = JanelaQualidadeAr.proxima(agora);
            assertEquals(em(hora, 0), proxima);
            assertTrue(JanelaQualidadeAr.permitida(proxima));
            agora = proxima; // o cálculo roda logo depois do disparo
        }
        assertEquals(em(Calendar.MARCH, 11, 7, 0), JanelaQualidadeAr.proxima(agora));
    }

    @Test
    public void depoisDasVinteEDuasVaiParaODiaSeguinteMesmoNaViradaDoMes() {
        assertEquals(em(Calendar.APRIL, 1, 7, 0),
                JanelaQualidadeAr.proxima(em(Calendar.MARCH, 31, 23, 30)));
    }
}
