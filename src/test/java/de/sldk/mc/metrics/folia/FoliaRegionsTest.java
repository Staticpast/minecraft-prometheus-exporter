package de.sldk.mc.metrics.folia;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.junit.jupiter.api.Test;

class FoliaRegionsTest {

    private final Logger logger = mock(Logger.class);
    private final RegionTickReader reader = mock(RegionTickReader.class);

    @Test
    void there_is_no_instance_when_the_server_is_not_folia() {
        assertThat(FoliaRegions.get(logger)).isNull();
    }

    @Test
    void tps_is_the_mean_of_the_regions_and_each_region_has_a_maximum_of_20() throws Exception {
        when(reader.readTps()).thenReturn(List.of(24d, 8d));

        assertThat(FoliaRegions.create(logger, () -> reader).getAverageTps()).hasValue(14d);
    }

    @Test
    void tick_durations_are_the_ticks_of_all_regions() throws Exception {
        when(reader.readTickDurations()).thenReturn(List.of(new long[] {1, 2}, new long[] {3}));

        assertThat(FoliaRegions.create(logger, () -> reader).getTickDurations()).containsExactly(1, 2, 3);
    }

    @Test
    void there_are_no_values_when_no_region_is_loaded() throws Exception {
        when(reader.readTps()).thenReturn(List.of());
        when(reader.readTickDurations()).thenReturn(List.of());

        assertNoValues(FoliaRegions.create(logger, () -> reader));
    }

    @Test
    void a_failed_lookup_gives_no_values_and_one_warning() {
        FoliaRegions regions = FoliaRegions.create(logger, () -> {
            throw new NoSuchMethodException("getTickReport5s");
        });

        assertNoValues(regions);
        verifyOneWarning();
    }

    @Test
    void a_failed_read_gives_no_values_and_one_warning() throws Exception {
        when(reader.readTps()).thenThrow(new IllegalAccessException());
        FoliaRegions regions = FoliaRegions.create(logger, () -> reader);

        assertNoValues(regions);
        assertNoValues(regions);
        verifyOneWarning();
    }

    private void assertNoValues(FoliaRegions regions) {
        assertThat(regions.getAverageTps()).isEmpty();
        assertThat(regions.getTickDurations()).isEmpty();
    }

    private void verifyOneWarning() {
        verify(logger, times(1)).log(eq(Level.WARNING), anyString(), any(Throwable.class));
    }
}
