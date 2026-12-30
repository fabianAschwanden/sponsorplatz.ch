package ch.sponsorplatz.benutzer;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface AppUserRepository extends JpaRepository<AppUser, UUID> {

    Optional<AppUser> findByEmail(String email);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select user from AppUser user where user.email = :email")
    Optional<AppUser> findeNachEmailMitSperre(@Param("email") String email);

    Optional<AppUser> findByVerifikationsToken(String verifikationsToken);

    Optional<AppUser> findByResetToken(String resetToken);

    boolean existsByEmail(String email);

    long countByAktivTrue();

    List<AppUser> findAllByOrderByRegistriertAmDesc();

    /**
     * Alle User mit einer bestimmten Plattform-Rolle — wird genutzt, um neue
     * Org-Registrierungen an alle PLATFORM_ADMINs zu pushen (In-App-Glocke
     * und E-Mail).
     */
    List<AppUser> findByPlatformRolle(PlatformRolle platformRolle);

    @Modifying
    @Query("""
            update AppUser user
            set user.totpBackupCodesHashed = :neueCodes
            where user.id = :userId
              and user.aktiv = true
              and user.totpBackupCodesHashed = :bisherigeCodes
            """)
    int verbraucheBackupCode(@Param("userId") UUID userId,
                             @Param("bisherigeCodes") String bisherigeCodes,
                             @Param("neueCodes") String neueCodes);
}
