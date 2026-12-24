package ch.sponsorplatz.vorteilsseite.application;

import ch.sponsorplatz.vorteilsseite.domain.ReichweiteArt;

import java.time.LocalDate;

public record VorteilsseiteReichweiteEintrag(LocalDate tag, ReichweiteArt art, long anzahl) {
}
