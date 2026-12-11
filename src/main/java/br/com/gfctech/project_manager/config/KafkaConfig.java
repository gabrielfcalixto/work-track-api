package br.com.gfctech.project_manager.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.TopicPartition;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaOperations;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.ExponentialBackOff;

import br.com.gfctech.project_manager.nfse.NfseRejectedException;

@Configuration
public class KafkaConfig {

    private static final Logger log = LoggerFactory.getLogger(KafkaConfig.class);

    @Bean
    NewTopic invoiceTopic(WorktrackProperties props) {
        // 3 partições: a chave é o id da fatura, então a ordem por fatura se mantém
        return TopicBuilder.name(props.kafka().invoiceTopic()).partitions(3).replicas(1).build();
    }

    @Bean
    NewTopic invoiceDeadLetterTopic(WorktrackProperties props) {
        return TopicBuilder.name(props.kafka().invoiceTopic() + "-dlt").partitions(3).replicas(1).build();
    }

    /**
     * Tenta de novo com backoff exponencial (1s, 2s, 4s, 8s) e, se continuar falhando,
     * publica na DLT na mesma partição. Erro de dado (nota recusada) não tem retry.
     */
    @Bean
    DefaultErrorHandler kafkaErrorHandler(KafkaOperations<Object, Object> template, WorktrackProperties props) {
        String dlt = props.kafka().invoiceTopic() + "-dlt";
        var recoverer = new DeadLetterPublishingRecoverer(template,
                (record, ex) -> new TopicPartition(dlt, record.partition()));
        ExponentialBackOff backOff = new ExponentialBackOff(1000, 2.0);
        backOff.setMaxAttempts(4);
        DefaultErrorHandler handler = new DefaultErrorHandler(recoverer, backOff);
        handler.addNotRetryableExceptions(NfseRejectedException.class, IllegalArgumentException.class);
        handler.setRetryListeners((record, ex, attempt) ->
                log.warn("Tentativa {} falhou para a mensagem {}: {}", attempt, record.key(), ex.getMessage()));
        return handler;
    }
}
