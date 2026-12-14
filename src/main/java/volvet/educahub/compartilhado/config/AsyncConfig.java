package volvet.educahub.compartilhado.config;

import java.util.concurrent.Executor;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * Execução fora da requisição (mesmo desenho do Hub e do CheckADV).
 *
 * emailTaskExecutor: grupo pequeno de threads só para e-mail, para que um SMTP lento não prenda
 * a tela do usuário nem as threads do servidor web. Uso:
 *
 * <pre>
 * &#64;Async("emailTaskExecutor")
 * &#64;TransactionalEventListener   // padrão AFTER_COMMIT: só envia se a gravação foi confirmada
 * public void aoAcontecerAlgo(AlgoAconteceuEvent evento) { ... }
 * </pre>
 *
 * Limitação conhecida: a fila fica em memória. Se a aplicação reiniciar com e-mails na fila,
 * eles se perdem. A tabela registro_envio_email mostra o que foi tentado.
 */
@Configuration(proxyBeanMethods = false)
@EnableAsync
public class AsyncConfig {

	@Bean(name = "emailTaskExecutor")
	Executor emailTaskExecutor() {
		ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
		executor.setCorePoolSize(1);
		executor.setMaxPoolSize(3);
		executor.setQueueCapacity(100);
		executor.setThreadNamePrefix("educahub-email-");
		executor.setWaitForTasksToCompleteOnShutdown(true);
		executor.setAwaitTerminationSeconds(10);
		executor.initialize();
		return executor;
	}
}
