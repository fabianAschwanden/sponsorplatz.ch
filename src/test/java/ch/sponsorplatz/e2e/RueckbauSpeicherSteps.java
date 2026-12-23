package ch.sponsorplatz.e2e;

import ch.sponsorplatz.shared.storage.StorageService;
import ch.sponsorplatz.shared.storage.lokal.LokalerStorageService;
import io.cucumber.java.de.Dann;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;

public class RueckbauSpeicherSteps {

    @Autowired
    private ApplicationContext applicationContext;

    @Dann("ist ausschliesslich der lokale Speicheradapter registriert")
    public void istNurDerLokaleSpeicheradapterRegistriert() {
        var storageServices = applicationContext.getBeansOfType(StorageService.class);

        assertThat(storageServices).hasSize(1);
        assertThat(storageServices.values())
                .singleElement()
                .isInstanceOf(LokalerStorageService.class);
    }
}
