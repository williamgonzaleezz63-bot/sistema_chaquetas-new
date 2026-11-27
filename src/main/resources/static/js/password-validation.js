function passwordError(password, required) {
    if (!password) return required ? "La contraseña es obligatoria." : "";
    if ([...password].length < 12) return "Debe tener al menos 12 caracteres.";
    if (new TextEncoder().encode(password).length > 72) return "Supera el máximo de 72 bytes UTF-8.";
    if (!/\p{Ll}/u.test(password) || !/\p{Lu}/u.test(password)
        || !/\p{Nd}/u.test(password) || !/[\p{P}\p{S}]/u.test(password)) {
        return "Agrega minúsculas, mayúsculas, números y símbolos.";
    }
    return "";
}

function fieldError(field) {
    if (field.hasAttribute("data-password-validation")) {
        return passwordError(field.value, field.dataset.passwordRequired === "true");
    }
    if (field.hasAttribute("data-password-confirm")) {
        if (!field.value && field.hasAttribute("data-validate-required")) {
            return "Confirma la contraseña.";
        }
        const password = document.getElementById(field.dataset.passwordConfirm);
        return field.value === password.value ? "" : "Las contraseñas no coinciden.";
    }
    if (field.hasAttribute("data-validate-required") && !field.value.trim()) {
        return "Completa este campo.";
    }
    if (field.hasAttribute("data-validate-email") && field.value
        && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(field.value.trim())) {
        return "Escribe un correo electrónico válido.";
    }
    return "";
}

function validateForm(form) {
    const fields = form.querySelectorAll(
        "[data-validate-required], [data-validate-email], [data-password-validation], [data-password-confirm]"
    );
    const errors = [];
    let firstInvalid = null;
    let valid = true;
    fields.forEach((field) => {
        const error = fieldError(field);
        field.setAttribute("aria-invalid", String(Boolean(error)));
        if (field.hasAttribute("data-password-validation")) {
            const feedback = field.parentElement.parentElement.querySelector("[data-password-feedback]");
            feedback.textContent = error || (field.value ? "La contraseña cumple los requisitos." : "");
        }
        if (error) {
            valid = false;
            if (!field.hasAttribute("data-password-validation")) errors.push(error);
            if (!firstInvalid) firstInvalid = field;
        }
    });
    const feedback = form.querySelector("[data-form-feedback]");
    if (feedback) feedback.textContent = [...new Set(errors)].join(" ");
    return { valid, firstInvalid };
}

document.querySelectorAll("[data-password-toggle]").forEach((button) => {
    button.addEventListener("click", () => {
        const input = document.getElementById(button.dataset.passwordToggle);
        const visible = input.type === "password";
        input.type = visible ? "text" : "password";
        button.textContent = visible ? "Ocultar" : "Mostrar";
        button.setAttribute("aria-label", visible ? "Ocultar contraseña" : "Mostrar contraseña");
        button.setAttribute("aria-pressed", String(visible));
    });
});

document.querySelectorAll("[data-validate-form]").forEach((form) => {
    form.addEventListener("input", () => validateForm(form));
    form.addEventListener("submit", (event) => {
        const result = validateForm(form);
        if (!result.valid) {
            event.preventDefault();
            result.firstInvalid.focus();
        }
    });
});
