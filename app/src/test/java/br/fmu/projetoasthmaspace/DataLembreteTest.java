package br.fmu.projetoasthmaspace;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

import org.junit.After;
import org.junit.Test;

import java.util.Locale;
import java.util.TimeZone;

import br.fmu.projetoasthmaspace.Core.Util.DataLembrete;

public class DataLembreteTest {

    private final TimeZone fuso = TimeZone.getDefault();
    private final Locale idioma = Locale.getDefault();

    @After
    public void restaurar() {
        TimeZone.setDefault(fuso);
        Locale.setDefault(idioma);
    }

    /** 2026-03-11 às 02:30 UTC ainda é dia 10, 23:30, em Brasília. */
    @Test
    public void naoDependeDoFusoNemDoIdiomaDoAparelho() {
        long quaseMeiaNoite = 1773196200000L;
        for (String id : new String[]{"America/Manaus", "America/Rio_Branco", "America/Sao_Paulo", "UTC", "Asia/Tokyo"}) {
            TimeZone.setDefault(TimeZone.getTimeZone(id));
            assertEquals(id, "2026-03-10", DataLembrete.hoje(quaseMeiaNoite));
            assertEquals(id, "2026-03-11", DataLembrete.hoje(quaseMeiaNoite + 30 * 60_000));
            assertEquals(id, "10 de março de 2026", DataLembrete.porExtenso("2026-03-10"));
        }
        Locale.setDefault(new Locale("ar", "EG"));
        assertEquals("2026-03-10", DataLembrete.hoje(quaseMeiaNoite));
        assertEquals("2026-03-10", DataLembrete.de(2026, 2, 10));
    }

    @Test
    public void vaiEVoltaDoCalendario() {
        assertArrayEquals(new int[]{2026, 0, 5}, DataLembrete.partes("2026-01-05"));
        assertEquals("2026-01-05", DataLembrete.de(2026, 0, 5));
    }
}
