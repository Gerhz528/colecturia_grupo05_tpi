package com.colecturia.backend.service;

import com.colecturia.backend.dto.ComprobanteConsultaResponse;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.MultiFormatWriter;
import com.google.zxing.WriterException;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.apache.pdfbox.pdmodel.graphics.image.LosslessFactory;
import org.springframework.stereotype.Service;

@Service
public class ComprobantePdfService {
    private static final Color TINTA = new Color(31, 41, 55);
    private static final Color ROJO = new Color(127, 29, 29);

    public byte[] generar(ComprobanteConsultaResponse comprobante) {
        try (PDDocument doc = new PDDocument();
                InputStream fuente = PDFont.class.getResourceAsStream("/org/apache/pdfbox/resources/ttf/LiberationSans-Regular.ttf");
                ByteArrayOutputStream bytes = new ByteArrayOutputStream()) {
            if (fuente == null) throw new IOException("Fuente de PDFBox no disponible");
            PDFont font = PDType0Font.load(doc, fuente);
            doc.getDocumentInformation().setTitle("Comprobante de pago " + comprobante.cobroId());
            doc.getDocumentInformation().setAuthor("Sistema de Colecturia - Grupo 05");
            try (Pagina pagina = new Pagina(doc, font)) {
                pagina.parrafo("Comprobante: " + comprobante.cobroId(), 9);
                pagina.parrafo("Fecha: " + comprobante.fechaCobro().format(DateTimeFormatter.ofPattern("dd/MM/uuuu HH:mm:ss"))
                        + " (America/El_Salvador)", 10);
                pagina.parrafo("Titular: " + comprobante.nombrePersona(), 11);
                pagina.parrafo("Código institucional: " + comprobante.carnet(), 10);
                pagina.parrafo("Medio de pago: " + comprobante.medioPago(), 10);
                pagina.parrafo("Estado: " + comprobante.estado(), 10);
                pagina.espacio(16);
                pagina.cabeceraDetalle();
                for (var detalle : comprobante.detalles()) pagina.detalle(detalle.getArancel(), detalle.getMonto());
                pagina.espacio(16);
                pagina.reservar(45);
                pagina.parrafo("TOTAL PAGADO: USD " + dinero(comprobante.total()), 16);
                pagina.reservar(190);
                pagina.espacio(10);
                float top = pagina.y;
                var image = LosslessFactory.createFromImage(doc, qr(comprobante.urlVerificacion()));
                pagina.stream.drawImage(image, 46, top - 135, 135, 135);
                pagina.texto(200, top - 15, "Verificación del comprobante", 11, ROJO);
                pagina.texto(200, top - 34, "Escanee el QR para consultar su estado actual.", 9, TINTA);
                pagina.texto(200, top - 52, "QR: " + comprobante.codigoQr(), 8, TINTA);
                float urlY = top - 73;
                for (String line : pagina.lineas(comprobante.urlVerificacion(), 8, 345)) {
                    pagina.texto(200, urlY, line, 8, TINTA);
                    urlY -= 12;
                }
                pagina.y = Math.min(top - 150, urlY - 10);
                pagina.parrafo("La reimpresión conserva el identificador y el QR del cobro original.", 8);
            }
            for (int i = 0; i < doc.getNumberOfPages(); i++) {
                try (PDPageContentStream footer = new PDPageContentStream(doc, doc.getPage(i),
                        PDPageContentStream.AppendMode.APPEND, true, true)) {
                    footer.beginText(); footer.setFont(font, 8); footer.setNonStrokingColor(TINTA);
                    footer.newLineAtOffset(46, 28);
                    footer.showText("Colecturia - Grupo 05  |  Pagina " + (i + 1) + " de " + doc.getNumberOfPages());
                    footer.endText();
                }
            }
            doc.save(bytes);
            return bytes.toByteArray();
        } catch (IOException | WriterException ex) {
            throw new IllegalStateException("No fue posible generar el comprobante PDF", ex);
        }
    }

    private BufferedImage qr(String value) throws WriterException {
        var matriz = new MultiFormatWriter().encode(value, BarcodeFormat.QR_CODE, 500, 500,
                Map.of(EncodeHintType.CHARACTER_SET, "UTF-8", EncodeHintType.MARGIN, 4,
                        EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M));
        BufferedImage image = new BufferedImage(matriz.getWidth(), matriz.getHeight(), BufferedImage.TYPE_INT_RGB);
        for (int x = 0; x < matriz.getWidth(); x++) {
            for (int y = 0; y < matriz.getHeight(); y++) image.setRGB(x, y, matriz.get(x, y) ? 0x000000 : 0xFFFFFF);
        }
        return image;
    }

    private static String dinero(BigDecimal value) { return value.setScale(2).toPlainString(); }

    private static class Pagina implements AutoCloseable {
        private final PDDocument doc;
        private final PDFont font;
        private PDPageContentStream stream;
        private float y;

        Pagina(PDDocument doc, PDFont font) throws IOException {
            this.doc = doc; this.font = font;
            nueva();
        }

        void nueva() throws IOException {
            if (stream != null) stream.close();
            PDPage page = new PDPage(PDRectangle.A4);
            doc.addPage(page);
            stream = new PDPageContentStream(doc, page);
            texto(46, 796, "UNIVERSIDAD DE EL SALVADOR", 12, ROJO);
            texto(46, 766, "COMPROBANTE DE PAGO", 21, TINTA);
            stream.setStrokingColor(ROJO); stream.setLineWidth(2);
            stream.moveTo(46, 751); stream.lineTo(549, 751); stream.stroke();
            y = 727;
        }

        void reservar(float alto) throws IOException { if (y - alto < 55) nueva(); }
        void espacio(float alto) throws IOException { reservar(alto); y -= alto; }

        void parrafo(String texto, float size) throws IOException {
            for (String line : lineas(texto, size, 503)) {
                reservar(size + 7); texto(46, y, line, size, TINTA); y -= size + 7;
            }
        }

        void cabeceraDetalle() throws IOException {
            reservar(38);
            texto(46, y, "CONCEPTO", 9, ROJO);
            texto(472, y, "MONTO USD", 9, ROJO);
            y -= 20;
        }

        void detalle(String concepto, BigDecimal monto) throws IOException {
            List<String> lines = lineas(concepto, 10, 405);
            if (y - Math.min(lines.size() * 16 + 9, 620) < 55) { nueva(); cabeceraDetalle(); }
            String importe = dinero(monto);
            texto(549 - font.getStringWidth(importe) * 10 / 1000, y, importe, 10, TINTA);
            for (String line : lines) {
                if (y - 16 < 55) { nueva(); cabeceraDetalle(); }
                texto(46, y, line, 10, TINTA); y -= 16;
            }
            y -= 9;
        }

        List<String> lineas(String original, float size, float maxWidth) throws IOException {
            String value = original == null ? "" : original.replaceAll("[\\p{Cntrl}]+", " ").trim();
            List<String> result = new ArrayList<>();
            StringBuilder line = new StringBuilder();
            for (String palabra : value.split("\\s+")) {
                String candidate = line.isEmpty() ? palabra : line + " " + palabra;
                if (font.getStringWidth(candidate) * size / 1000 <= maxWidth) {
                    if (!line.isEmpty()) line.append(' ');
                    line.append(palabra);
                    continue;
                }
                if (!line.isEmpty()) { result.add(line.toString()); line.setLength(0); }
                // Una URL o palabra demasiado larga tambien debe caber, sin perder caracteres.
                for (int offset = 0; offset < palabra.length();) {
                    int cp = palabra.codePointAt(offset);
                    String letra = new String(Character.toChars(cp));
                    if (font.getStringWidth(line + letra) * size / 1000 > maxWidth && !line.isEmpty()) {
                        result.add(line.toString()); line.setLength(0);
                    }
                    line.append(letra);
                    offset += Character.charCount(cp);
                }
            }
            if (!line.isEmpty() || result.isEmpty()) result.add(line.toString());
            return result;
        }

        void texto(float x, float y, String value, float size, Color color) throws IOException {
            stream.beginText(); stream.setFont(font, size); stream.setNonStrokingColor(color);
            stream.newLineAtOffset(x, y); stream.showText(value); stream.endText();
        }

        @Override public void close() throws IOException { if (stream != null) stream.close(); }
    }
}
