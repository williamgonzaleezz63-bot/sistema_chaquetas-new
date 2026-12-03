document.addEventListener("DOMContentLoaded", () => {
    const items = document.querySelector("#dispatch-items");
    const template = document.querySelector("#dispatch-item-template");
    const addButton = document.querySelector("[data-dispatch-add]");
    const form = items?.closest("form");

    if (!items || !template || !addButton || !form) {
        return;
    }

    const updateRemoveButtons = () => {
        const rows = items.querySelectorAll(".dispatch-item");
        rows.forEach((row) => {
            row.querySelector("[data-dispatch-remove]").disabled = rows.length === 1;
        });
    };

    addButton.addEventListener("click", () => {
        items.append(template.content.cloneNode(true));
        updateRemoveButtons();
    });

    items.addEventListener("click", (event) => {
        const removeButton = event.target.closest("[data-dispatch-remove]");
        if (removeButton && items.querySelectorAll(".dispatch-item").length > 1) {
            removeButton.closest(".dispatch-item").remove();
            updateRemoveButtons();
        }
    });

    items.addEventListener("input", (event) => event.target.setCustomValidity(""));
    items.addEventListener("change", (event) => event.target.setCustomValidity(""));

    form.addEventListener("submit", (event) => {
        const rows = [...items.querySelectorAll(".dispatch-item")];
        let completeRows = 0;
        for (const row of rows) {
            const variant = row.querySelector("select");
            const quantity = row.querySelector("input");
            const hasVariant = variant.value !== "";
            const hasQuantity = quantity.value !== "";
            variant.setCustomValidity("");
            quantity.setCustomValidity("");

            if (hasVariant && hasQuantity) {
                completeRows += 1;
            } else if (hasVariant) {
                quantity.setCustomValidity("Indica la cantidad para esta variante.");
            } else if (hasQuantity) {
                variant.setCustomValidity("Selecciona la variante correspondiente.");
            }
        }

        const invalidField = rows.flatMap((row) => [...row.querySelectorAll("select, input")])
            .find((field) => !field.validity.valid);
        if (invalidField) {
            event.preventDefault();
            invalidField.reportValidity();
        } else if (completeRows === 0) {
            event.preventDefault();
            const firstVariant = rows[0].querySelector("select");
            firstVariant.setCustomValidity("Agrega al menos una variante al despacho.");
            firstVariant.reportValidity();
        }
    });

    updateRemoveButtons();
});
