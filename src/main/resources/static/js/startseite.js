(() => {
    const builder = document.getElementById("builder-preview");
    const builderButtons = [...document.querySelectorAll(".builder-option")];
    const builderName = document.getElementById("builder-package-name");
    const previewTitle = document.getElementById("builder-preview-title");
    const previewList = document.getElementById("builder-preview-list");
    const activeOffers = new Set(["stand", "newsletter", "schnuppern", "qr", "performance", "member-benefit"]);

    function renderBuilder() {
        if (!builder || !previewList || !previewTitle) return;
        const selected = builderButtons.filter(button => button.getAttribute("aria-pressed") === "true");
        previewTitle.textContent = builderName?.value.trim() || builder.dataset.defaultTitle || "";
        previewList.replaceChildren(...selected.map(button => {
            const item = document.createElement("li");
            const isActive = activeOffers.has(button.dataset.offer);
            item.textContent = `${isActive ? builder.dataset.activeLabel : builder.dataset.passiveLabel} · ${button.dataset.label}`;
            return item;
        }));
    }

    builderButtons.forEach(button => button.addEventListener("click", () => {
        button.setAttribute("aria-pressed", String(button.getAttribute("aria-pressed") !== "true"));
        renderBuilder();
    }));
    builderName?.addEventListener("input", renderBuilder);
    renderBuilder();

    const search = document.getElementById("demo-search");
    const filters = document.getElementById("search-filters");
    const results = [...document.querySelectorAll(".search-result")];
    search?.addEventListener("input", () => {
        if (!(search instanceof HTMLInputElement)) return;
        const terms = search.value.trim().toLocaleLowerCase().split(/\s+/).filter(Boolean);
        results.forEach(result => {
            const searchable = `${result.textContent} ${result.dataset.terms}`.toLocaleLowerCase();
            result.hidden = terms.some(term => !searchable.includes(term));
        });
        if (filters) {
            const query = search.value.trim();
            filters.textContent = query
                ? `${filters.dataset.searchLabel}: ${query} · ${filters.dataset.activeLabel}`
                : filters.dataset.defaultText;
        }
    });
    document.getElementById("demo-reset")?.addEventListener("click", () => {
        if (!(search instanceof HTMLInputElement)) return;
        search.value = "";
        search.dispatchEvent(new Event("input", { bubbles: true }));
        search.focus();
    });

    const signup = document.getElementById("signup-form");
    const steps = [...document.querySelectorAll(".signup-step")];
    const stepStatus = document.getElementById("form-step-status");
    const progress = [...document.querySelectorAll("[data-progress]")];
    const roleField = signup?.querySelector('input[name="rolle"]');
    const roleChoices = [...(signup?.querySelectorAll("[data-role-choice]") || [])];
    const roleFields = [...(signup?.querySelectorAll("[data-role-fields]") || [])];
    const consentLabel = document.getElementById("consent-label");
    let currentStep = 1;

    function showStep(step, focus = true) {
        currentStep = step;
        if (signup) {
            signup.noValidate = true;
            signup.classList.add("enhanced");
        }
        steps.forEach(section => {
            const active = Number(section.dataset.step) === step;
            section.toggleAttribute("data-active", active);
            section.hidden = !active;
        });
        progress.forEach(item => {
            const number = Number(item.dataset.progress);
            item.classList.toggle("is-current", number === step);
            item.classList.toggle("is-done", number < step);
            if (number === step) item.setAttribute("aria-current", "step");
            else item.removeAttribute("aria-current");
        });
        const title = progress[step - 1]?.querySelector("span")?.textContent?.trim() || "";
        if (stepStatus) stepStatus.textContent = `${signup?.dataset.stepLabel || ""} ${step} / ${steps.length} · ${title}`;
        const firstControl = steps.find(section => Number(section.dataset.step) === step)
            ?.querySelector('input:not([type="hidden"]):not([disabled]), select:not([disabled]), button');
        if (focus) firstControl?.focus({ preventScroll: true });
    }

    function validateStep(step, report = true) {
        const section = steps.find(item => Number(item.dataset.step) === step);
        const required = [...(section?.querySelectorAll("[required]") || [])]
            .filter(control => !control.disabled);
        const invalid = required.find(control => !control.checkValidity());
        if (invalid) {
            if (report) {
                invalid.reportValidity();
                invalid.focus();
            }
            return false;
        }
        return true;
    }

    document.querySelectorAll("[data-next]").forEach(button => button.addEventListener("click", () => {
        const step = Number(button.dataset.next);
        if (validateStep(step)) showStep(step + 1);
    }));
    document.querySelectorAll("[data-previous]").forEach(button => button.addEventListener("click", () => {
        showStep(Number(button.dataset.previous) - 1);
    }));

    signup?.addEventListener("submit", event => {
        for (let step = 1; step <= currentStep; step += 1) {
            if (!validateStep(step, false)) {
                event.preventDefault();
                showStep(step);
                validateStep(step);
                return;
            }
        }
    });

    function chooseRole(selectedRole) {
        const role = selectedRole === "sponsor" ? "sponsor" : "verein";
        if (roleField instanceof HTMLInputElement) roleField.value = role.toUpperCase();
        roleChoices.forEach(choice => {
            choice.checked = choice.dataset.roleChoice === role;
        });
        roleFields.forEach(fields => {
            const active = fields.dataset.roleFields === role;
            fields.hidden = !active;
            fields.querySelectorAll("select").forEach(select => {
                select.disabled = !active;
            });
        });
        if (consentLabel) {
            consentLabel.textContent = role === "sponsor"
                ? consentLabel.dataset.sponsorText || ""
                : consentLabel.dataset.clubText || "";
        }
    }

    roleChoices.forEach(choice => choice.addEventListener("change", () => {
        chooseRole(choice.dataset.roleChoice);
    }));

    const draftKey = "sponsorplatz-startseite-entwurf-v1";
    const draftStatus = document.getElementById("draft-status");
    const privateDraftFields = new Set([
        "vorname", "nachname", "email", "telefon", "funktion", "einwilligung", "homepage", "rolle", "rolle-auswahl"
    ]);
    const draftFields = [...(signup?.querySelectorAll("input, select, textarea") || [])]
        .filter(field => field.name && !privateDraftFields.has(field.name)
            && field.type !== "hidden" && field.type !== "submit" && !field.name.startsWith("_"));
    document.getElementById("save-draft")?.addEventListener("click", () => {
        try {
            const draft = Object.fromEntries(draftFields.map(field => [
                field.type === "checkbox" ? field.name + ":" + field.value : field.name,
                field.type === "checkbox" ? field.checked : field.value
            ]));
            localStorage.setItem(draftKey, JSON.stringify(draft));
            if (draftStatus) draftStatus.textContent = signup?.dataset.savedLabel || "";
        } catch {
            if (draftStatus) draftStatus.textContent = signup?.dataset.saveFailedLabel || "";
        }
    });
    document.getElementById("delete-draft")?.addEventListener("click", () => {
        try {
            localStorage.removeItem(draftKey);
            if (draftStatus) draftStatus.textContent = signup?.dataset.deletedLabel || "";
        } catch {
            if (draftStatus) draftStatus.textContent = signup?.dataset.saveFailedLabel || "";
        }
    });
    try {
        const saved = JSON.parse(localStorage.getItem(draftKey) || "{}");
        if (!saved || typeof saved !== "object" || Array.isArray(saved)) throw new TypeError("Ungültiger Entwurf");
        draftFields.forEach(field => {
            if (field.type === "checkbox") field.checked = saved[field.name + ":" + field.value] === true;
            else if (typeof saved[field.name] === "string") field.value = saved[field.name];
        });
    } catch {
        if (draftStatus) draftStatus.textContent = signup?.dataset.saveFailedLabel || "";
    }

    const shareButton = document.getElementById("share-link");
    const shareStatus = document.getElementById("share-status");
    const shareFallback = document.getElementById("share-fallback");
    const shareFallbackUrl = document.getElementById("share-fallback-url");
    shareButton?.addEventListener("click", async () => {
        const link = new URL("/", window.location.origin).toString();
        try {
            await navigator.clipboard.writeText(link);
            if (shareStatus) shareStatus.textContent = signup?.dataset.sharedLabel || "";
        } catch {
            if (shareFallback instanceof HTMLElement && shareFallbackUrl instanceof HTMLInputElement) {
                shareFallback.hidden = false;
                shareFallbackUrl.value = link;
                shareFallbackUrl.focus();
                shareFallbackUrl.select();
            }
        }
    });

    const params = new URLSearchParams(window.location.search);
    chooseRole(params.get("rolle") || roleField?.value.toLowerCase() || "verein");
    const signupName = signup?.querySelector('[name="organisationsName"]');
    if (params.get("name") && signupName instanceof HTMLInputElement) signupName.value = params.get("name");

    showStep(1, false);
    if (window.location.hash === "#anmelden") {
        document.getElementById("anmelden")?.scrollIntoView({ block: "start" });
        signup?.querySelector("#organisation")?.focus({ preventScroll: true });
    }
})();
