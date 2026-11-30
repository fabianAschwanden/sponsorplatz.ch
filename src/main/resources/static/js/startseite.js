(() => {
    const form = document.getElementById("engagement-filter");
    form?.addEventListener("change", event => {
        if (event.target instanceof HTMLSelectElement) form.requestSubmit();
    });

    const nameField = document.getElementById("quickstart-name");
    document.querySelector("[data-start-verein]")?.addEventListener("click", () => {
        const name = nameField instanceof HTMLInputElement ? nameField.value.trim() : "";
        const ziel = new URL("/", window.location.origin);
        ziel.searchParams.set("rolle", "verein");
        const sprache = document.documentElement.lang.split("-")[0];
        if (sprache) ziel.searchParams.set("lang", sprache);
        if (name) ziel.searchParams.set("name", name);
        ziel.hash = "anmelden";
        window.location.assign(ziel);
    });

    const suche = document.getElementById("demo-search");
    const treffer = [...document.querySelectorAll(".search-result")];
    suche?.addEventListener("input", () => {
        if (!(suche instanceof HTMLInputElement)) return;
        const begriffe = suche.value.trim().toLocaleLowerCase().split(/\s+/).filter(Boolean);
        treffer.forEach(karte => {
            const text = `${karte.textContent} ${karte.getAttribute("data-terms")}`.toLocaleLowerCase();
            karte.hidden = begriffe.some(begriff => !text.includes(begriff));
        });
    });
})();
