document.querySelectorAll("[data-copy-target]").forEach((button) => {
    button.addEventListener("click", async () => {
        const field = document.getElementById(button.dataset.copyTarget);
        const status = document.querySelector("[data-copy-status]");
        if (!(field instanceof HTMLInputElement) || !status) {
            return;
        }
        field.select();
        field.setSelectionRange(0, field.value.length);
        try {
            await navigator.clipboard.writeText(field.value);
            status.textContent = button.dataset.copiedMessage;
        } catch {
            status.textContent = button.dataset.copyFallbackMessage;
        }
    });
});
