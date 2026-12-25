package ch.sponsorplatz.vorteilsseite.adapter.out.persistenz;

import ch.sponsorplatz.vorteilsseite.application.PartnerbetriebAblagePort;
import ch.sponsorplatz.vorteilsseite.domain.Partnerbetrieb;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class PartnerbetriebJpaAdapter implements PartnerbetriebAblagePort {

    private final PartnerbetriebRepository partnerbetriebe;

    public PartnerbetriebJpaAdapter(PartnerbetriebRepository partnerbetriebe) {
        this.partnerbetriebe = partnerbetriebe;
    }

    @Override
    @Transactional
    public void speichere(Partnerbetrieb partnerbetrieb) {
        partnerbetriebe.save(new PartnerbetriebEntity(partnerbetrieb));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Partnerbetrieb> findeNachId(UUID id) {
        return partnerbetriebe.findById(id).map(PartnerbetriebEntity::alsDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Partnerbetrieb> findeFuerVorteilsseite(UUID vorteilsseiteId) {
        return partnerbetriebe.findByVorteilsseiteId(vorteilsseiteId).stream()
                .map(PartnerbetriebEntity::alsDomain)
                .toList();
    }

    @Override
    @Transactional
    public void entferne(UUID id) {
        partnerbetriebe.deleteById(id);
    }
}
