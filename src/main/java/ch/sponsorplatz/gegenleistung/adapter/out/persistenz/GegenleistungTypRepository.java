package ch.sponsorplatz.gegenleistung.adapter.out.persistenz;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface GegenleistungTypRepository extends JpaRepository<GegenleistungTypEntity, String> {

    List<GegenleistungTypEntity> findAllByOrderByPositionAsc();
}
