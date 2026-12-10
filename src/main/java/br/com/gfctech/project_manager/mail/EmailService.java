package br.com.gfctech.project_manager.mail;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionalEventListener;

import br.com.gfctech.project_manager.config.WorktrackProperties;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;

/**
 * Antes o e-mail era enviado no meio da transação: se o SMTP demorasse, a request
 * travava; se o banco desse rollback depois, o e-mail já tinha saído.
 * Agora quem quer mandar e-mail publica um evento e o envio acontece
 * só depois do commit, numa thread separada.
 */
@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    private final ApplicationEventPublisher publisher;
    private final JavaMailSender mailSender;
    private final String from;

    public EmailService(ApplicationEventPublisher publisher, JavaMailSender mailSender, WorktrackProperties props) {
        this.publisher = publisher;
        this.mailSender = mailSender;
        this.from = props.mail().from();
    }

    /** Agenda o envio pra depois do commit da transação atual (ou na hora, se não houver transação). */
    public void sendAfterCommit(EmailMessage message) {
        publisher.publishEvent(message);
    }

    @Async
    @TransactionalEventListener(fallbackExecution = true)
    public void onEmailRequested(EmailMessage message) {
        try {
            sendNow(message);
        } catch (Exception e) {
            // e-mail de notificação não pode derrubar o fluxo principal
            log.error("Falha ao enviar e-mail '{}' para {}", message.subject(), message.to(), e);
        }
    }

    /** Envio síncrono. Usado por quem precisa saber se deu certo (ex.: envio da NFS-e). */
    public void sendNow(EmailMessage message) throws MessagingException {
        MimeMessage mime = mailSender.createMimeMessage();
        MimeMessageHelper helper = new MimeMessageHelper(mime, !message.attachments().isEmpty(), "UTF-8");
        helper.setFrom(from);
        helper.setTo(message.to());
        helper.setSubject(message.subject());
        helper.setText(message.body(), false);
        for (EmailMessage.Attachment a : message.attachments()) {
            helper.addAttachment(a.filename(), new ByteArrayResource(a.content()), a.contentType());
        }
        mailSender.send(mime);
        log.info("E-mail '{}' enviado", message.subject());
    }
}
