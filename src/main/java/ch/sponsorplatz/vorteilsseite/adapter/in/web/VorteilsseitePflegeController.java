package ch.sponsorplatz.vorteilsseite.adapter.in.web;

import ch.sponsorplatz.benutzer.AppUserService;
import ch.sponsorplatz.shared.config.ModelAttributeNames;
import ch.sponsorplatz.vorteilsseite.application.VorteilPflegeView;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteBereichView;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteNichtGefundenException;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseitePflegeView;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteService;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteVorteilDaten;
import ch.sponsorplatz.vorteilsseite.application.VorteilsseiteZugriffVerweigertException;
import ch.sponsorplatz.vorteilsseite.domain.VorteilArt;
import ch.sponsorplatz.vorteilsseite.domain.VorteilZielgruppe;
import jakarta.validation.Valid;
import org.springframework.context.MessageSource;
import org.springframework.http.HttpStatus;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.context.i18n.LocaleContextHolder;

import java.util.Arrays;
import java.util.UUID;

@Controller
public class VorteilsseitePflegeController {

    private static final String VORLAGE_UEBERSICHT = "vorteilsseite/verwaltung";
    private static final String VORLAGE_PFLEGE = "vorteilsseite/pflege";
    private static final String VORLAGE_VORTEIL = "vorteilsseite/vorteil-form";
    private static final String VORLAGE_TEILEN_KIT = "vorteilsseite/teilen-kit";

    private final VorteilsseiteService anwendung;
    private final AppUserService benutzer;
    private final MessageSource nachrichten;

    public VorteilsseitePflegeController(
            VorteilsseiteService anwendung,
            AppUserService benutzer,
            MessageSource nachrichten) {
        this.anwendung = anwendung;
        this.benutzer = benutzer;
        this.nachrichten = nachrichten;
    }

    @GetMapping("/organisationen/{slug}/vorteilsseiten")
    public String uebersicht(@PathVariable String slug, Model model) {
        model.addAttribute(ModelAttributeNames.VORTEILSSEITE_BEREICH, anwendung.bereich(slug));
        model.addAttribute(ModelAttributeNames.ORGANISATIONS_SLUG, slug);
        if (!model.containsAttribute(ModelAttributeNames.VORTEILSSEITE_ANLEGEN_FORM)) {
            model.addAttribute(ModelAttributeNames.VORTEILSSEITE_ANLEGEN_FORM, new VorteilsseiteAnlegenForm());
        }
        return VORLAGE_UEBERSICHT;
    }

    @PostMapping("/organisationen/{slug}/vorteilsseiten")
    public String legeAn(
            @PathVariable String slug,
            @Valid @ModelAttribute(ModelAttributeNames.VORTEILSSEITE_ANLEGEN_FORM) VorteilsseiteAnlegenForm form,
            BindingResult binding,
            Authentication authentication,
            Model model,
            RedirectAttributes redirect) {
        if (binding.hasErrors()) {
            model.addAttribute(ModelAttributeNames.VORTEILSSEITE_BEREICH, anwendung.bereich(slug));
            model.addAttribute(ModelAttributeNames.ORGANISATIONS_SLUG, slug);
            return VORLAGE_UEBERSICHT;
        }
        String kurzlink = anwendung.legeAn(slug, form.getVereinId(), benutzerId(authentication));
        erfolgsmeldung(redirect, "vorteilsseite.pflege.angelegt");
        return redirect(slug, kurzlink);
    }

    @GetMapping("/organisationen/{slug}/vorteilsseite/{kurzlink}/pflege")
    public String pflege(
            @PathVariable String slug, @PathVariable String kurzlink, Model model) {
        model.addAttribute(ModelAttributeNames.VORTEILSSEITE_PFLEGE_VIEW, anwendung.pflege(slug, kurzlink));
        model.addAttribute(ModelAttributeNames.ORGANISATIONS_SLUG, slug);
        model.addAttribute(ModelAttributeNames.VORTEILSSEITE_EINSTELLUNGEN_FORM, einstellungen(slug, kurzlink));
        if (!model.containsAttribute(ModelAttributeNames.VORTEIL_FORM)) {
            model.addAttribute(ModelAttributeNames.VORTEIL_FORM, new VorteilForm());
        }
        model.addAttribute(ModelAttributeNames.VORTEIL_ARTEN, Arrays.asList(VorteilArt.values()));
        model.addAttribute(ModelAttributeNames.VORTEIL_ZIELGRUPPEN, Arrays.asList(VorteilZielgruppe.values()));
        return VORLAGE_PFLEGE;
    }

    @GetMapping("/organisationen/{slug}/vorteilsseite/{kurzlink}/teilen")
    public String teilenKit(
            @PathVariable String slug, @PathVariable String kurzlink, Model model) {
        model.addAttribute(ModelAttributeNames.VORTEILSSEITE_TEILEN_KIT,
                anwendung.teilenKit(slug, kurzlink));
        model.addAttribute(ModelAttributeNames.ORGANISATIONS_SLUG, slug);
        return VORLAGE_TEILEN_KIT;
    }

    @GetMapping(
            value = "/organisationen/{slug}/vorteilsseite/{kurzlink}/teilen/plakat.pdf",
            produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> ladePlakat(
            @PathVariable String slug, @PathVariable String kurzlink) {
        byte[] pdf = anwendung.plakat(slug, kurzlink);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename("vorteilsseite-" + kurzlink + ".pdf")
                                .build()
                                .toString())
                .body(pdf);
    }

    @PostMapping("/organisationen/{slug}/vorteilsseite/{kurzlink}/einstellungen")
    public String speichereEinstellungen(
            @PathVariable String slug,
            @PathVariable String kurzlink,
            @ModelAttribute(ModelAttributeNames.VORTEILSSEITE_EINSTELLUNGEN_FORM)
                    VorteilsseiteEinstellungenForm form,
            Authentication authentication,
            RedirectAttributes redirect) {
        anwendung.aktualisiereEinstellungen(
                slug, kurzlink, form.isPartnerinMitNamen(), form.getEinloesenSchritte(), benutzerId(authentication));
        erfolgsmeldung(redirect, "vorteilsseite.pflege.gespeichert");
        return redirect(slug, kurzlink);
    }

    @PostMapping("/organisationen/{slug}/vorteilsseite/{kurzlink}/vorteile")
    public String legeVorteilAn(
            @PathVariable String slug,
            @PathVariable String kurzlink,
            @Valid @ModelAttribute(ModelAttributeNames.VORTEIL_FORM) VorteilForm form,
            BindingResult binding,
            Authentication authentication,
            Model model,
            RedirectAttributes redirect) {
        if (binding.hasErrors()) {
            ladePflegeModel(slug, kurzlink, model);
            return VORLAGE_PFLEGE;
        }
        anwendung.speichereVorteil(slug, kurzlink, null, daten(form), benutzerId(authentication));
        erfolgsmeldung(redirect, "vorteilsseite.pflege.gespeichert");
        return redirect(slug, kurzlink);
    }

    @GetMapping("/organisationen/{slug}/vorteilsseite/{kurzlink}/vorteil/{vorteilId}")
    public String bearbeiteVorteil(
            @PathVariable String slug,
            @PathVariable String kurzlink,
            @PathVariable UUID vorteilId,
            Model model) {
        VorteilsseitePflegeView seite = anwendung.pflege(slug, kurzlink);
        pruefePartner(seite);
        VorteilPflegeView vorteil = seite.vorteile().stream()
                .filter(eintrag -> eintrag.id().equals(vorteilId))
                .findFirst()
                .orElseThrow(VorteilsseiteNichtGefundenException::new);
        model.addAttribute(ModelAttributeNames.VORTEILSSEITE_PFLEGE_VIEW, seite);
        model.addAttribute(ModelAttributeNames.ORGANISATIONS_SLUG, slug);
        model.addAttribute(ModelAttributeNames.VORTEIL_FORM, formular(vorteil));
        model.addAttribute(ModelAttributeNames.VORTEIL_ARTEN, Arrays.asList(VorteilArt.values()));
        model.addAttribute(ModelAttributeNames.VORTEIL_ZIELGRUPPEN, Arrays.asList(VorteilZielgruppe.values()));
        model.addAttribute(ModelAttributeNames.VORTEIL_ID, vorteilId);
        return VORLAGE_VORTEIL;
    }

    @PostMapping("/organisationen/{slug}/vorteilsseite/{kurzlink}/vorteil/{vorteilId}")
    public String speichereVorteil(
            @PathVariable String slug,
            @PathVariable String kurzlink,
            @PathVariable UUID vorteilId,
            @Valid @ModelAttribute(ModelAttributeNames.VORTEIL_FORM) VorteilForm form,
            BindingResult binding,
            Authentication authentication,
            Model model,
            RedirectAttributes redirect) {
        if (binding.hasErrors()) {
            VorteilsseitePflegeView seite = anwendung.pflege(slug, kurzlink);
            pruefePartner(seite);
            model.addAttribute(ModelAttributeNames.VORTEILSSEITE_PFLEGE_VIEW, seite);
            model.addAttribute(ModelAttributeNames.ORGANISATIONS_SLUG, slug);
            model.addAttribute(ModelAttributeNames.VORTEIL_ARTEN, Arrays.asList(VorteilArt.values()));
            model.addAttribute(ModelAttributeNames.VORTEIL_ZIELGRUPPEN, Arrays.asList(VorteilZielgruppe.values()));
            model.addAttribute(ModelAttributeNames.VORTEIL_ID, vorteilId);
            return VORLAGE_VORTEIL;
        }
        anwendung.speichereVorteil(slug, kurzlink, vorteilId, daten(form), benutzerId(authentication));
        erfolgsmeldung(redirect, "vorteilsseite.pflege.gespeichert");
        return redirect(slug, kurzlink);
    }

    @PostMapping("/organisationen/{slug}/vorteilsseite/{kurzlink}/vorteil/{vorteilId}/entfernen")
    public String entferneVorteil(
            @PathVariable String slug,
            @PathVariable String kurzlink,
            @PathVariable UUID vorteilId,
            Authentication authentication,
            RedirectAttributes redirect) {
        anwendung.entferneVorteil(slug, kurzlink, vorteilId, benutzerId(authentication));
        erfolgsmeldung(redirect, "vorteilsseite.pflege.gespeichert");
        return redirect(slug, kurzlink);
    }

    @PostMapping("/organisationen/{slug}/vorteilsseite/{kurzlink}/vorteil/{vorteilId}/verschieben/{richtung}")
    public String verschiebeVorteil(
            @PathVariable String slug,
            @PathVariable String kurzlink,
            @PathVariable UUID vorteilId,
            @PathVariable int richtung,
            Authentication authentication,
            RedirectAttributes redirect) {
        anwendung.verschiebeVorteil(
                slug, kurzlink, vorteilId, richtung, benutzerId(authentication));
        erfolgsmeldung(redirect, "vorteilsseite.pflege.gespeichert");
        return redirect(slug, kurzlink);
    }

    @PostMapping("/organisationen/{slug}/vorteilsseite/{kurzlink}/freigeben")
    public String erteileFreigabe(
            @PathVariable String slug,
            @PathVariable String kurzlink,
            Authentication authentication,
            RedirectAttributes redirect) {
        anwendung.erteileFreigabe(slug, kurzlink, benutzerId(authentication));
        erfolgsmeldung(redirect, "vorteilsseite.pflege.freigabeErteilt");
        return redirect(slug, kurzlink);
    }

    @PostMapping("/organisationen/{slug}/vorteilsseite/{kurzlink}/freigabe-zurueckziehen")
    public String zieheFreigabeZurueck(
            @PathVariable String slug,
            @PathVariable String kurzlink,
            Authentication authentication,
            RedirectAttributes redirect) {
        anwendung.zieheFreigabeZurueck(slug, kurzlink, benutzerId(authentication));
        erfolgsmeldung(redirect, "vorteilsseite.pflege.freigabeZurueckgezogen");
        return redirect(slug, kurzlink);
    }

    @ExceptionHandler(VorteilsseiteZugriffVerweigertException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public void zugriffVerweigert() {
    }

    @ExceptionHandler(VorteilsseiteNichtGefundenException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public void nichtGefunden() {
    }

    private VorteilsseiteEinstellungenForm einstellungen(String slug, String kurzlink) {
        VorteilsseitePflegeView seite = anwendung.pflege(slug, kurzlink);
        VorteilsseiteEinstellungenForm form = new VorteilsseiteEinstellungenForm();
        form.setPartnerinMitNamen(seite.partnerinMitNamen());
        form.setEinloesenSchritte(seite.einloesenSchritte());
        return form;
    }

    private void ladePflegeModel(String slug, String kurzlink, Model model) {
        VorteilsseitePflegeView seite = anwendung.pflege(slug, kurzlink);
        pruefePartner(seite);
        model.addAttribute(ModelAttributeNames.VORTEILSSEITE_PFLEGE_VIEW, seite);
        model.addAttribute(ModelAttributeNames.ORGANISATIONS_SLUG, slug);
        model.addAttribute(ModelAttributeNames.VORTEILSSEITE_EINSTELLUNGEN_FORM, einstellungen(slug, kurzlink));
        model.addAttribute(ModelAttributeNames.VORTEIL_ARTEN, Arrays.asList(VorteilArt.values()));
        model.addAttribute(ModelAttributeNames.VORTEIL_ZIELGRUPPEN, Arrays.asList(VorteilZielgruppe.values()));
    }

    private UUID benutzerId(Authentication authentication) {
        return benutzer.findeIdNachEmail(authentication.getName());
    }

    private void erfolgsmeldung(RedirectAttributes redirect, String nachrichtenSchluessel) {
        redirect.addFlashAttribute(
                ModelAttributeNames.ERFOLGS_MELDUNG,
                nachrichten.getMessage(nachrichtenSchluessel, null, LocaleContextHolder.getLocale()));
    }

    private static String redirect(String slug, String kurzlink) {
        return "redirect:/organisationen/" + slug + "/vorteilsseite/" + kurzlink + "/pflege";
    }

    private static void pruefePartner(VorteilsseitePflegeView seite) {
        if (!seite.istPartner()) {
            throw new VorteilsseiteZugriffVerweigertException();
        }
    }

    private static VorteilsseiteVorteilDaten daten(VorteilForm form) {
        return new VorteilsseiteVorteilDaten(
                form.getArt(), form.getTitel(), form.getKurztext(), form.getZielgruppe(),
                form.getHinweisPartnerin(), form.getHinweisAnderswo(), form.getGueltigBis());
    }

    private static VorteilForm formular(VorteilPflegeView view) {
        VorteilForm form = new VorteilForm();
        form.setArt(view.art());
        form.setTitel(view.titel());
        form.setKurztext(view.kurztext());
        form.setZielgruppe(view.zielgruppe());
        form.setHinweisPartnerin(view.hinweisPartnerin());
        form.setHinweisAnderswo(view.hinweisAnderswo());
        form.setGueltigBis(view.gueltigBis());
        return form;
    }
}
