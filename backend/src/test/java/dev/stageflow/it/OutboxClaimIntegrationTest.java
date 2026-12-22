package dev.stageflow.it;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;

import dev.stageflow.mail.EmailCategory;
import dev.stageflow.mail.EmailMessage;
import dev.stageflow.mail.OutboxEmail;
import dev.stageflow.mail.OutboxEmailRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;

/** Two dispatchers must never both send the same e-mail (lease claim), and a dead dispatcher's lease must expire. */
class OutboxClaimIntegrationTest extends AbstractIntegrationTest {

    @Autowired OutboxEmailRepository outbox;

    @Test
    void exactlyOneOfManyConcurrentDispatchersClaimsAnEmail() throws Exception {
        OutboxEmail e = outbox.save(new OutboxEmail(null, uniqueEmail("claim"), EmailCategory.ACCOUNT, new EmailMessage("s", "t", "h"), null));
        Instant now = Instant.now().plusSeconds(1);
        ExecutorService pool = Executors.newFixedThreadPool(8);
        try {
            List<Callable<Integer>> calls = java.util.stream.IntStream.range(0, 8)
                    .<Callable<Integer>>mapToObj(i -> () -> outbox.claim(e.getId(), now, now.plus(Duration.ofMinutes(2)))).toList();
            int winners = 0;
            for (Future<Integer> f : pool.invokeAll(calls)) winners += f.get();
            assertThat(winners).isEqualTo(1);
        } finally {
            pool.shutdownNow();
        }
        assertThat(outbox.findDueIds(now, PageRequest.of(0, 50))).doesNotContain(e.getId());
    }

    @Test
    void anExpiredLeaseCanBeClaimedAgain_deliveryIsAtLeastOnce() {
        OutboxEmail e = outbox.save(new OutboxEmail(null, uniqueEmail("lease"), EmailCategory.ACCOUNT, new EmailMessage("s", "t", "h"), null));
        Instant now = Instant.now().plusSeconds(1);
        assertThat(outbox.claim(e.getId(), now, now.plusSeconds(120))).isEqualTo(1);
        assertThat(outbox.claim(e.getId(), now.plusSeconds(10), now.plusSeconds(130))).isZero();      // lease still valid
        assertThat(outbox.claim(e.getId(), now.plusSeconds(200), now.plusSeconds(320))).isEqualTo(1); // lease expired
    }
}
