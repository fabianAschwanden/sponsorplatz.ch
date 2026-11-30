(() => {
    const form = document.getElementById("engagement-filter");
    form?.addEventListener("change", event => {
        if (event.target instanceof HTMLSelectElement) form.requestSubmit();
    });

    const builder = document.getElementById("builder-preview");
    const builderButtons = [...document.querySelectorAll(".builder-option")];
    const builderName = document.getElementById("builder-package-name");
    const builderMembers = document.getElementById("builder-members");
    const previewTitle = document.getElementById("builder-preview-title");
    const previewList = document.getElementById("builder-preview-list");
    const previewCount = document.getElementById("builder-preview-count");
    const activeOffers = new Set(["stand", "newsletter", "schnuppern", "qr", "performance", "member-benefit"]);

    function renderBuilder() {
        if (!builder || !previewList || !previewCount || !previewTitle) return;
        const selected = builderButtons.filter(button => button.getAttribute("aria-pressed") === "true");
        previewTitle.textContent = builderName?.value.trim() || builder.dataset.defaultTitle || "";
        previewList.replaceChildren(...selected.map(button => {
            const item = document.createElement("li");
            const isActive = activeOffers.has(button.dataset.offer);
            item.textContent = `${isActive ? builder.dataset.activeLabel : builder.dataset.passiveLabel} · ${button.dataset.label}`;
            return item;
        }));
        const activeCount = selected.filter(button => activeOffers.has(button.dataset.offer)).length;
        const passiveCount = selected.length - activeCount;
        const members = Number.parseInt(builderMembers?.value || "", 10);
        const detail = Number.isFinite(members) && members > 0
            ? ` · ${new Intl.NumberFormat(document.documentElement.lang || "de-CH").format(members)} ${builder.dataset.membersLabel}`
            : "";
        previewCount.textContent = `${activeCount} ${builder.dataset.activeCountLabel} · ${passiveCount} ${builder.dataset.passiveCountLabel}${detail}`;
    }

    builderButtons.forEach(button => button.addEventListener("click", () => {
        const selected = button.getAttribute("aria-pressed") === "true";
        button.setAttribute("aria-pressed", String(!selected));
        renderBuilder();
    }));
    builderName?.addEventListener("input", renderBuilder);
    builderMembers?.addEventListener("input", renderBuilder);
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

    const quickstart = document.getElementById("quickstart");
    const quickstartRoleField = quickstart?.querySelector('input[name="quickstartRole"]');
    const quickstartRoleButtons = [...(quickstart?.querySelectorAll("[data-quickstart-role]") || [])];
    function chooseQuickstartRole(selectedRole) {
        const role = selectedRole === "sponsor" ? "sponsor" : "verein";
        if (quickstartRoleField instanceof HTMLInputElement) quickstartRoleField.value = role;
        if (roleField instanceof HTMLInputElement) roleField.value = role.toUpperCase();
        quickstartRoleButtons.forEach(button => {
            const selected = button.dataset.quickstartRole === role;
            button.setAttribute("aria-pressed", String(selected));
            button.classList.toggle("is-selected", selected);
        });
    }
    quickstartRoleButtons.forEach(button => button.addEventListener("click", () => {
        chooseQuickstartRole(button.dataset.quickstartRole);
    }));
    quickstart?.addEventListener("submit", event => {
        event.preventDefault();
        const selectedRole = quickstartRoleField instanceof HTMLInputElement
            ? quickstartRoleField.value : "verein";
        const name = quickstart.querySelector('input[name="name"]')?.value.trim() || "";
        const target = new URL("/", window.location.origin);
        target.searchParams.set("rolle", selectedRole);
        if (name) target.searchParams.set("name", name);
        target.hash = "anmelden";
        window.location.assign(target);
    });

    document.querySelectorAll(".role-picker [data-role], .mobile-cta [data-role]").forEach(link => link.addEventListener("click", event => {
        const selectedRole = link.dataset.role;
        if (!selectedRole || !roleField) return;
        event.preventDefault();
        const name = quickstart?.querySelector('[name="name"]')?.value.trim()
            || signup?.querySelector('[name="organisationsName"]')?.value.trim() || "";
        if (roleField.value.toLowerCase() === selectedRole) {
            const organisation = signup?.querySelector('[name="organisationsName"]');
            if (organisation instanceof HTMLInputElement && name) organisation.value = name;
            document.getElementById("anmelden")?.scrollIntoView({ behavior: "smooth" });
            return;
        }
        const target = new URL("/", window.location.origin);
        target.searchParams.set("rolle", selectedRole);
        if (name) target.searchParams.set("name", name);
        target.hash = "anmelden";
        window.location.assign(target);
    }));

    const builderUse = document.getElementById("builder-use");
    builderUse?.addEventListener("click", () => {
        const packageName = signup?.querySelector('[name="paketname"]');
        if (packageName && builderName instanceof HTMLInputElement) packageName.value = builderName.value;
        builderButtons.forEach(button => {
            const checkbox = signup?.querySelector(`[name="gegenleistungen"][value="${button.dataset.pilotOffer || button.dataset.offer}"]`);
            if (checkbox instanceof HTMLInputElement) checkbox.checked = button.getAttribute("aria-pressed") === "true";
        });
        if (builderMembers instanceof HTMLInputElement) {
            const count = signup?.querySelector('[name="mitgliederzahl"]');
            if (count instanceof HTMLInputElement) count.value = builderMembers.value;
        }
        document.getElementById("anmelden")?.scrollIntoView({ behavior: "smooth" });
    });

    const draftKey = "sponsorplatz-startseite-entwurf-v1";
    const draftStatus = document.getElementById("draft-status");
    const privateDraftFields = new Set(["vorname", "nachname", "email", "telefon", "funktion", "einwilligung", "homepage", "rolle"]);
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
    const role = params.get("rolle");
    chooseQuickstartRole(role || roleField?.value.toLowerCase() || "verein");
    const quickstartName = quickstart?.querySelector('input[name="name"]');
    const signupName = signup?.querySelector('[name="organisationsName"]');
    if (params.get("name") && quickstartName instanceof HTMLInputElement) quickstartName.value = params.get("name");
    if (params.get("name") && signupName instanceof HTMLInputElement) signupName.value = params.get("name");

    showStep(1, false);
    if (window.location.hash === "#anmelden") {
        document.getElementById("anmelden")?.scrollIntoView({ block: "start" });
        signup?.querySelector('input:not([type="hidden"]):not([disabled])')?.focus({ preventScroll: true });
    }

    const mobileCta = document.getElementById("mobile-cta");
    const signupSection = document.getElementById("anmelden");
    if (mobileCta && signupSection && "IntersectionObserver" in window) {
        new IntersectionObserver(entries => {
            entries.forEach(entry => {
                mobileCta.hidden = entry.isIntersecting;
            });
        }).observe(signupSection);
    }
})();
