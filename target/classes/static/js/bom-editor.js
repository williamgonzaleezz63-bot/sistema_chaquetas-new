document.addEventListener("DOMContentLoaded", () => {
    const rows = document.querySelector("#bom-rows");
    const template = document.querySelector("#bom-row-template");
    const addButton = document.querySelector("[data-bom-add]");
    const form = document.querySelector("#variant-form");

    if (!rows || !template || !addButton || !form) {
        return;
    }

    const updateRemoveButtons = () => {
        const rowList = rows.querySelectorAll(".bom-row");
        rowList.forEach((row) => {
            row.querySelector("[data-bom-remove]").disabled = rowList.length === 1;
        });
    };

    addButton.addEventListener("click", () => {
        rows.append(template.content.cloneNode(true));
        updateRemoveButtons();
    });

    rows.addEventListener("click", (event) => {
        const removeButton = event.target.closest("[data-bom-remove]");
        if (removeButton && rows.querySelectorAll(".bom-row").length > 1) {
            removeButton.closest(".bom-row").remove();
            updateRemoveButtons();
        }
    });

    rows.addEventListener("input", (event) => {
        event.target.setCustomValidity("");
    });

    rows.addEventListener("change", (event) => {
        event.target.setCustomValidity("");
    });

    form.addEventListener("submit", (event) => {
        const rowList = [...rows.querySelectorAll(".bom-row")];
        const completedRows = rowList.filter((row) => {
            const material = row.querySelector("select");
            const quantity = row.querySelector("input");
            const hasMaterial = material.value !== "";
            const hasQuantity = quantity.value !== "";

            material.setCustomValidity("");
            quantity.setCustomValidity("");

            if (hasMaterial && !hasQuantity) {
                quantity.setCustomValidity("Indica la cantidad requerida para este material.");
                return false;
            }
            if (!hasMaterial && hasQuantity) {
                material.setCustomValidity("Selecciona el material correspondiente a esta cantidad.");
                return false;
            }
            return hasMaterial && hasQuantity;
        });

        const invalidField = rowList.flatMap((row) => [...row.querySelectorAll("select, input")])
            .find((field) => !field.validity.valid);
        if (invalidField) {
            event.preventDefault();
            invalidField.reportValidity();
            return;
        }

        if (completedRows.length === 0) {
            event.preventDefault();
            const firstMaterial = rowList[0].querySelector("select");
            firstMaterial.setCustomValidity("Agrega al menos un material a la receta.");
            firstMaterial.reportValidity();
        }
    });

    updateRemoveButtons();
});
