package com.colecturia.backend.service;

import com.colecturia.backend.dto.ComprobanteConsultaResponse;
import com.colecturia.backend.dto.ComprobanteResponse.DetalleComprobante;
import com.google.zxing.*;
import com.google.zxing.common.HybridBinarizer;
import java.awt.image.BufferedImage;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.IntStream;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;

class ComprobantePdfServiceTests {
    private final ComprobantePdfService service = new ComprobantePdfService();

    @Test
    void producesReadablePdfWithSpanishNamesAndQrThatCanBeScannedFromRenderedPage() throws Exception {
        var response = ejemplo(List.of(new DetalleComprobante("Carné universitario", new BigDecimal("3.00")),
                new DetalleComprobante("Matrícula Ciclo II-2026", new BigDecimal("10.50"))));
        byte[] bytes = service.generar(response);
        try (var doc = Loader.loadPDF(bytes)) {
            assertThat(doc.getNumberOfPages()).isEqualTo(1);
            String text = new PDFTextStripper().getText(doc);
            assertThat(text).contains(response.cobroId().toString(), "María José Álvarez", "Carné universitario",
                    "Matrícula Ciclo II-2026", "TOTAL PAGADO: USD 13.50", "Pagina 1 de 1");
            BufferedImage page = new PDFRenderer(doc).renderImageWithDPI(0, 150);
            int[] rgb = page.getRGB(0, 0, page.getWidth(), page.getHeight(), null, 0, page.getWidth());
            var bitmap = new BinaryBitmap(new HybridBinarizer(new RGBLuminanceSource(page.getWidth(), page.getHeight(), rgb)));
            var decoded = new MultiFormatReader().decode(bitmap,
                    Map.of(DecodeHintType.POSSIBLE_FORMATS, List.of(BarcodeFormat.QR_CODE), DecodeHintType.TRY_HARDER, true));
            assertThat(decoded.getText()).isEqualTo(response.urlVerificacion());
        }
        Path output = Path.of("target", "bloque3", "comprobante-demo.pdf");
        Files.createDirectories(output.getParent());
        Files.write(output, bytes);
    }

    @Test
    void longConceptsAndManyDetailsContinueOnNewPagesWithoutLosingLines() throws Exception {
        var detalles = IntStream.rangeClosed(1, 90).mapToObj(i -> new DetalleComprobante(
                "Concepto " + i + " - " + "Descripción académica extensa para comprobar la reimpresión. ".repeat(3),
                new BigDecimal("0.15"))).toList();
        byte[] bytes = service.generar(ejemplo(detalles));
        try (var doc = Loader.loadPDF(bytes)) {
            assertThat(doc.getNumberOfPages()).isGreaterThan(1);
            String text = new PDFTextStripper().getText(doc);
            for (int i = 1; i <= 90; i++) assertThat(text).contains("Concepto " + i + " -");
            assertThat(text).contains("TOTAL PAGADO: USD 13.50", "Pagina " + doc.getNumberOfPages() + " de " + doc.getNumberOfPages());
        }
        Files.createDirectories(Path.of("target", "bloque3"));
        Files.write(Path.of("target", "bloque3", "comprobante-multipagina.pdf"), bytes);
    }

    private ComprobanteConsultaResponse ejemplo(List<DetalleComprobante> detalles) {
        UUID id = UUID.fromString("10000000-0000-4000-8000-000000000003");
        UUID qr = UUID.fromString("20000000-0000-4000-8000-000000000003");
        return new ComprobanteConsultaResponse(id, qr, "IT-DEMO-003", "María José Álvarez", "EFECTIVO",
                new BigDecimal("13.50"), LocalDateTime.of(2026,12,9,9,15), detalles, "VALIDO", null,
                "http://localhost:8081/api/v1/public/qr/" + qr);
    }
}
