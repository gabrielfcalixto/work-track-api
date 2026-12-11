package br.com.gfctech.project_manager.billing;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.text.NumberFormat;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import org.openpdf.text.Document;
import org.openpdf.text.Element;
import org.openpdf.text.Font;
import org.openpdf.text.FontFactory;
import org.openpdf.text.PageSize;
import org.openpdf.text.Paragraph;
import org.openpdf.text.Phrase;
import org.openpdf.text.pdf.PdfPCell;
import org.openpdf.text.pdf.PdfPTable;
import org.openpdf.text.pdf.PdfWriter;
import org.springframework.stereotype.Component;

/** PDF da fatura: cabeçalho, itens por projeto, totais e dados da NFS-e. */
@Component
public class InvoicePdfGenerator {

    private static final Locale PT_BR = Locale.of("pt", "BR");
    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")
            .withZone(ZoneId.of("America/Sao_Paulo"));
    private static final Color CINZA = new Color(240, 240, 240);

    public byte[] generate(InvoiceEntity invoice) {
        NumberFormat moeda = NumberFormat.getCurrencyInstance(PT_BR);
        Font titulo = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 18);
        Font negrito = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10);
        Font normal = FontFactory.getFont(FontFactory.HELVETICA, 10);
        Font pequeno = FontFactory.getFont(FontFactory.HELVETICA, 8, Color.GRAY);

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.A4, 40, 40, 40, 40);
        PdfWriter.getInstance(doc, out);
        doc.open();

        doc.add(new Paragraph("Fatura de serviços", titulo));
        doc.add(new Paragraph("Competência " + invoice.getReferenceMonth() + "  •  Fatura nº " + invoice.getId(), normal));
        doc.add(new Paragraph(" "));

        var client = invoice.getClient();
        doc.add(new Paragraph("Tomador", negrito));
        doc.add(new Paragraph(client.getRazaoSocial() != null ? client.getRazaoSocial() : client.getName(), normal));
        doc.add(new Paragraph((client.getCnpj() != null ? "CNPJ " + client.getCnpj() : "CPF " + client.getCpf())
                + "  •  " + client.getEmail(), normal));
        doc.add(new Paragraph(" "));

        PdfPTable table = new PdfPTable(new float[] {5, 1.5f, 2, 2});
        table.setWidthPercentage(100);
        for (String h : new String[] {"Projeto", "Horas", "Valor/hora", "Total"}) {
            PdfPCell cell = new PdfPCell(new Phrase(h, negrito));
            cell.setBackgroundColor(CINZA);
            cell.setPadding(6);
            table.addCell(cell);
        }
        for (InvoiceItemEntity item : invoice.getItems()) {
            table.addCell(cell(item.getProjectName(), normal, Element.ALIGN_LEFT));
            table.addCell(cell(item.getHours().toPlainString(), normal, Element.ALIGN_RIGHT));
            table.addCell(cell(moeda.format(item.getHourlyRate()), normal, Element.ALIGN_RIGHT));
            table.addCell(cell(moeda.format(item.getAmount()), normal, Element.ALIGN_RIGHT));
        }
        doc.add(table);
        doc.add(new Paragraph(" "));

        doc.add(total("Total de horas", invoice.getTotalHours().toPlainString(), negrito));
        doc.add(total("ISS (" + invoice.getIssRate().movePointRight(2).stripTrailingZeros().toPlainString() + "%)",
                moeda.format(invoice.getIssAmount()), normal));
        doc.add(total("Valor dos serviços", moeda.format(invoice.getAmount()), titulo));
        doc.add(new Paragraph(" "));

        if (invoice.getNfseNumber() != null) {
            doc.add(new Paragraph("NFS-e nº " + invoice.getNfseNumber() + "  •  Código de verificação "
                    + invoice.getNfseVerificationCode(), negrito));
            if (invoice.getNfseIssuedAt() != null) {
                doc.add(new Paragraph("Emitida em " + DATA.format(invoice.getNfseIssuedAt()), normal));
            }
        } else {
            doc.add(new Paragraph("NFS-e ainda não emitida.", normal));
        }
        doc.add(new Paragraph(" "));
        doc.add(new Paragraph("Fechada por " + invoice.getClosedBy() + " em " + DATA.format(invoice.getClosedAt())
                + ". Documento gerado pelo WorkTrack.", pequeno));

        doc.close();
        return out.toByteArray();
    }

    private PdfPCell cell(String text, Font font, int align) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setHorizontalAlignment(align);
        cell.setPadding(5);
        return cell;
    }

    private Paragraph total(String label, String value, Font font) {
        Paragraph p = new Paragraph(label + ":  " + value, font);
        p.setAlignment(Element.ALIGN_RIGHT);
        return p;
    }
}
