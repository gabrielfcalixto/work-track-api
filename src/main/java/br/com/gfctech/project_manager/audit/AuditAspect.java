package br.com.gfctech.project_manager.audit;

import java.lang.reflect.Method;
import java.time.Clock;

import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.AfterReturning;
import org.aspectj.lang.annotation.Aspect;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;

import br.com.gfctech.project_manager.config.RequestIdFilter;
import br.com.gfctech.project_manager.security.CurrentUser;

/**
 * Grava a auditoria depois que o método termina sem erro. Como roda dentro da
 * mesma transação do serviço, se o commit falhar o registro some junto:
 * não fica log de uma coisa que não aconteceu.
 */
@Aspect
@Component
public class AuditAspect {

    private final AuditLogRepository repository;
    private final CurrentUser currentUser;
    private final Clock clock;

    public AuditAspect(AuditLogRepository repository, CurrentUser currentUser, Clock clock) {
        this.repository = repository;
        this.currentUser = currentUser;
        this.clock = clock;
    }

    @AfterReturning(pointcut = "@annotation(audited)", returning = "result")
    public void record(JoinPoint jp, Audited audited, Object result) {
        repository.save(new AuditLogEntity(clock.instant(), currentUser.auditName(), audited.action(),
                audited.entity(), resolveId(jp, result), MDC.get(RequestIdFilter.MDC_KEY)));
    }

    private String resolveId(JoinPoint jp, Object result) {
        Object id = idOf(result);
        if (id == null) {
            for (Object arg : jp.getArgs()) {
                if (arg instanceof Long l) {
                    id = l;
                    break;
                }
            }
        }
        return id == null ? null : id.toString();
    }

    private Object idOf(Object obj) {
        if (obj == null) {
            return null;
        }
        for (String name : new String[] {"getId", "id"}) {
            try {
                Method m = obj.getClass().getMethod(name);
                return m.invoke(obj);
            } catch (ReflectiveOperationException ignored) {
                // tenta o próximo
            }
        }
        return null;
    }
}
