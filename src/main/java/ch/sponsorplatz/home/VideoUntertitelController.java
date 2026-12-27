package ch.sponsorplatz.home;

import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class VideoUntertitelController {

    @GetMapping(value = "/video/sponsorplatz-erklaert-de.vtt", produces = "text/vtt")
    Resource deutscheUntertitel() {
        return new ClassPathResource("static/video/sponsorplatz-erklaert-de.vtt");
    }
}
