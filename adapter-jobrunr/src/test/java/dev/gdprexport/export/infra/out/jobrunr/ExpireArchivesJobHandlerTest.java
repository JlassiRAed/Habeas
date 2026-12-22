package dev.gdprexport.export.infra.out.jobrunr;

import dev.gdprexport.export.domain.ExpiryIncompleteException;
import dev.gdprexport.export.port.in.ExpireArchivesUseCase;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class ExpireArchivesJobHandlerTest {

    private final ExpireArchivesUseCase expireArchives = mock(ExpireArchivesUseCase.class);
    private final ExpireArchivesJobHandler handler = new ExpireArchivesJobHandler(expireArchives);

    @Test
    void expiresTheArchives() {
        handler.run(new ExpireArchivesJobRequest());

        verify(expireArchives).expire();
    }

    @Test
    void letsAnIncompleteExpiryFailSoTheJobIsRetried() {
        doThrow(new ExpiryIncompleteException(1)).when(expireArchives).expire();

        assertThatThrownBy(() -> handler.run(new ExpireArchivesJobRequest()))
                .isInstanceOf(ExpiryIncompleteException.class);
    }

    @Test
    void theRequestIsHandledByThisHandler() {
        assertThat(new ExpireArchivesJobRequest().getJobRequestHandler()).isEqualTo(ExpireArchivesJobHandler.class);
    }
}
