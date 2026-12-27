package br.projetoasthmaspace.wear;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class NivelArTest {

    @Test
    public void cadaNivelTemOSeuTitulo() {
        assertEquals("🟢 Ar bom", NivelAr.titulo(1));
        assertEquals("🟡 Ar razoável", NivelAr.titulo(2));
        assertEquals("🟠 Ar moderado", NivelAr.titulo(3));
        assertEquals("🔴 Ar ruim", NivelAr.titulo(4));
        assertEquals("🟣 Ar muito ruim", NivelAr.titulo(5));
    }

    @Test
    public void valorForaDaEscalaNaoDizQueOArEstaBom() {
        assertEquals("🔵 Qualidade do ar", NivelAr.titulo(0));
        assertEquals("🔵 Qualidade do ar", NivelAr.titulo(6));
    }

    @Test
    public void soRuimEMuitoRuimSaoGraves() {
        assertFalse(NivelAr.grave(3));
        assertTrue(NivelAr.grave(4));
        assertTrue(NivelAr.grave(5));
    }
}
