package br.fmu.projetoasthmaspace;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import javax.xml.parsers.DocumentBuilderFactory;

/** As telas têm fundo escuro fixo: se o tema acompanhar o celular, os textos somem no modo claro. */
public class TemaSempreEscuroTest {

    private static final String TEMA_BASE = "Base.Theme.ProjetoAsthmaSpace";

    @Test
    public void temaBaseEhEscuroEmTodasAsVariacoes() throws Exception {
        List<String> pais = new ArrayList<>();
        for (File pasta : new File("src/main/res").listFiles((dir, nome) -> nome.startsWith("values"))) {
            for (File arquivo : pasta.listFiles((dir, nome) -> nome.endsWith(".xml"))) {
                NodeList estilos = DocumentBuilderFactory.newInstance().newDocumentBuilder()
                        .parse(arquivo).getElementsByTagName("style");
                for (int i = 0; i < estilos.getLength(); i++) {
                    Element estilo = (Element) estilos.item(i);
                    if (TEMA_BASE.equals(estilo.getAttribute("name"))) pais.add(estilo.getAttribute("parent"));
                }
            }
        }

        assertTrue("Tema base não encontrado", !pais.isEmpty());
        for (String pai : pais) assertEquals("Theme.Material3.Dark.NoActionBar", pai);
    }
}
