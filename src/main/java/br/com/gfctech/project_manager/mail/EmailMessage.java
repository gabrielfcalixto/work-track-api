package br.com.gfctech.project_manager.mail;

import java.util.List;

/** E-mail a ser enviado depois do commit. Anexos são opcionais. */
public record EmailMessage(String to, String subject, String body, List<Attachment> attachments) {

    public record Attachment(String filename, String contentType, byte[] content) {}

    public static EmailMessage text(String to, String subject, String body) {
        return new EmailMessage(to, subject, body, List.of());
    }
}
