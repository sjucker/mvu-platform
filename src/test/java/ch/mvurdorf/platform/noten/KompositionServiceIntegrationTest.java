package ch.mvurdorf.platform.noten;

import ch.mvurdorf.platform.jooq.tables.daos.KompositionDao;
import ch.mvurdorf.platform.service.StorageService;
import ch.mvurdorf.platform.testing.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;

import static ch.mvurdorf.platform.noten.NotenFormat.KONZERTMAPPE;
import static ch.mvurdorf.platform.noten.NotenFormat.MARSCHBUCH;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class KompositionServiceIntegrationTest extends AbstractIntegrationTest {

    private final KompositionDao kompositionDao = new KompositionDao(jooqDsl.configuration());
    private final KompositionService service = new KompositionService(jooqDsl, kompositionDao, mock(StorageService.class));

    @Test
    void insert() {
        service.insert(new KompositionDto(null, "Florentiner", "Fucik", null, MARSCHBUCH, null, "Marsch", 0));

        assertThat(kompositionDao.findAll())
                .singleElement()
                .satisfies(komposition -> {
                    assertThat(komposition.getTitel()).isEqualTo("Florentiner");
                    assertThat(komposition.getKomponist()).isEqualTo("Fucik");
                    assertThat(komposition.getFormat()).isEqualTo("MARSCHBUCH");
                    assertThat(komposition.getComment()).isEqualTo("Marsch");
                });
    }

    @Test
    void update() {
        service.insert(new KompositionDto(null, "Florentiner", "Fucik", null, MARSCHBUCH, null, null, 0));
        var id = kompositionDao.findAll().getFirst().getId();

        service.update(new KompositionDto(id, "Florentiner Marsch", "Julius Fucik", "Arr. X", KONZERTMAPPE, null, null, 0));

        var updated = kompositionDao.findById(id);
        assertThat(updated.getTitel()).isEqualTo("Florentiner Marsch");
        assertThat(updated.getArrangeur()).isEqualTo("Arr. X");
        assertThat(updated.getFormat()).isEqualTo("KONZERTMAPPE");
    }
}
