package ch.sponsorplatz.vorteilsseite.adapter.out.persistenz;

import ch.sponsorplatz.vorteilsseite.application.BeitragAblagePort;
import ch.sponsorplatz.vorteilsseite.domain.Beitrag;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class BeitragJpaAdapter implements BeitragAblagePort {

    private final BeitragRepository beitraege;

    public BeitragJpaAdapter(BeitragRepository beitraege) {
        this.beitraege = beitraege;
    }

    @Override
    @Transactional
    public void speichere(Beitrag beitrag) {
        beitraege.save(new BeitragEntity(beitrag));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Beitrag> findeNachId(UUID beitragId) {
        return beitraege.findById(beitragId).map(BeitragEntity::alsDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Beitrag> findeFuerVorteilsseite(UUID vorteilsseiteId) {
        return beitraege.findByVorteilsseiteIdOrderByDatumDescErstelltAmDesc(vorteilsseiteId).stream()
                .map(BeitragEntity::alsDomain)
                .toList();
    }

    @Override
    @Transactional
    public void entferne(UUID beitragId) {
        beitraege.deleteById(beitragId);
    }
}
