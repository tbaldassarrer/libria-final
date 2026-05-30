document.addEventListener("DOMContentLoaded", function () {
  const previewContainer = document.getElementById("favoriteQuotesPreview");
  const openModalButton = document.getElementById("openQuotesModal");
  const addQuoteButton = document.getElementById("addFavoriteQuoteButton");
  const showMoreButton = document.getElementById("showMoreQuotesButton");
  const modal = document.getElementById("favoriteQuotesModal");
  const modalOverlay = document.getElementById("favoriteQuotesOverlay");
  const closeButton = document.getElementById("closeQuotesModal");
  const listContainer = document.getElementById("favoriteQuotesList");
  const form = document.getElementById("favoriteQuoteForm");
  const quoteIdInput = document.getElementById("favoriteQuoteId");
  const quoteTextInput = document.getElementById("favoriteQuoteText");
  const quoteWorkInput = document.getElementById("favoriteQuoteWork");
  const quotePublicInput = document.getElementById("favoriteQuotePublic");
  const quoteAuthorOptions = document.getElementById("favoriteQuoteAuthorOptions");
  const submitButton = document.getElementById("favoriteQuoteSubmit");
  const cancelButton = document.getElementById("favoriteQuoteCancel");
  const modalTitle = modal.querySelector(".favorite-quotes-modal__header h3");

  if (!previewContainer || !modal || !form || !listContainer) {
    return;
  }

  let quotes = [];
  let visiblePreviewCount = 2;
  const csrfToken = document.querySelector('meta[name="_csrf"]')?.content || "";
  const csrfHeader = document.querySelector('meta[name="_csrf_header"]')?.content || "X-CSRF-TOKEN";

  updateAuthorOptionsVisibility();
  loadQuotes();

  openModalButton?.addEventListener("click", function () {
    openQuotesModal("list");
  });

  showMoreButton?.addEventListener("click", function () {
    visiblePreviewCount += 4;
    renderPreview();
  });

  addQuoteButton?.addEventListener("click", function () {
    resetQuoteForm();
    openQuotesModal("add");
  });

  closeButton?.addEventListener("click", closeQuotesModal);
  modalOverlay?.addEventListener("click", closeQuotesModal);
  cancelButton?.addEventListener("click", function () {
    resetQuoteForm();
    if (modal.style.display === "block") {
      setModalMode("list");
    }
  });

  form.addEventListener("submit", function (event) {
    event.preventDefault();
    saveQuote();
  });

  quotePublicInput?.addEventListener("change", updateAuthorOptionsVisibility);

  function loadQuotes() {
    fetch("/favoriteQuotes")
      .then(response => {
        if (!response.ok) {
          throw new Error(`HTTP ${response.status}`);
        }
        return response.json();
      })
      .then(data => {
        quotes = Array.isArray(data.quotes) ? data.quotes : [];
        visiblePreviewCount = 2;
        renderPreview();
        renderQuotesList();
      })
      .catch(error => {
        console.error("No se pudieron cargar las citas favoritas:", error);
      });
  }

  function renderPreview() {
    previewContainer.innerHTML = "";
    const previewQuotes = quotes.slice(0, visiblePreviewCount);

    if (previewQuotes.length === 0) {
      previewContainer.innerHTML = '<p class="favorite-quotes-empty">Aun no tienes citas favoritas guardadas.</p>';
      if (showMoreButton) showMoreButton.style.display = "none";
      return;
    }

    previewQuotes.forEach(quote => {
      const article = document.createElement("article");
      article.className = "favorite-quote-preview";
      article.innerHTML = `
        <p class="favorite-quote-preview__text"><em>"${escapeHtml(quote.texto)}"</em></p>
        <p class="favorite-quote-preview__work">- ${escapeHtml(quote.obra)}</p>
      `;
      previewContainer.appendChild(article);
    });

    if (showMoreButton) {
      showMoreButton.style.display = quotes.length > previewQuotes.length ? "inline-flex" : "none";
    }
  }

  function renderQuotesList() {
    listContainer.innerHTML = "";

    if (quotes.length === 0) {
      listContainer.innerHTML = '<p class="favorite-quotes-empty">No hay citas guardadas todavia.</p>';
      return;
    }

    quotes.forEach(quote => {
      const item = document.createElement("article");
      item.className = "favorite-quote-card";
      const privacyText = quote.publicInLibriaToday
        ? `Publicada en Libria Hoy como ${quote.publishName ? "tu nombre" : "anonimo"}`
        : "Solo visible en tus citas favoritas";
      item.innerHTML = `
        <p class="favorite-quote-card__text">"${escapeHtml(quote.texto)}"</p>
        <p class="favorite-quote-card__work">- ${escapeHtml(quote.obra)}</p>
        <p class="favorite-quote-card__privacy">${escapeHtml(privacyText)}</p>
        <div class="favorite-quote-card__actions">
          <button type="button" class="favorite-quote-card__button" data-action="edit">Editar</button>
          <button type="button" class="favorite-quote-card__button favorite-quote-card__button--danger" data-action="delete">Eliminar</button>
        </div>
      `;

      item.querySelector('[data-action="edit"]').addEventListener("click", function () {
        quoteIdInput.value = quote.idCita;
        quoteTextInput.value = quote.texto;
        quoteWorkInput.value = quote.obra;
        quotePublicInput.checked = Boolean(quote.publicInLibriaToday);
        setAuthorChoice(quote.publishName ? "name" : "anonymous");
        updateAuthorOptionsVisibility();
        submitButton.textContent = "Guardar cambios";
        openQuotesModal("edit");
        quoteTextInput.focus();
      });

      item.querySelector('[data-action="delete"]').addEventListener("click", function () {
        confirmDeleteQuote(quote);
      });

      listContainer.appendChild(item);
    });
  }

  function saveQuote() {
    const texto = quoteTextInput.value.trim();
    const obra = quoteWorkInput.value.trim();

    if (!texto || !obra) {
      showQuotesAlert("Atencion", "Escribe la cita y la obra.", "warning");
      return;
    }

    const isEditing = Boolean(quoteIdInput.value);
    const endpoint = isEditing ? "/favoriteQuotes/update" : "/favoriteQuotes";
    const body = new URLSearchParams();
    body.set("texto", texto);
    body.set("obra", obra);
    body.set("publicInLibriaToday", String(Boolean(quotePublicInput?.checked)));
    body.set("publishName", String(getAuthorChoice() === "name"));
    if (isEditing) {
      body.set("idCita", quoteIdInput.value);
    }

    fetch(endpoint, {
      method: "POST",
      headers: {
        "Content-Type": "application/x-www-form-urlencoded; charset=UTF-8",
        [csrfHeader]: csrfToken
      },
      body: body.toString()
    })
      .then(async response => {
        let data = {};
        try {
          data = await response.json();
        } catch (error) {
          data = {};
        }

        if (!response.ok) {
          throw new Error(data.message || `HTTP ${response.status}`);
        }

        return data;
      })
      .then(data => {
        if (!data.success) {
          throw new Error(data.message || "No se pudo guardar la cita.");
        }

        quotes = Array.isArray(data.quotes) ? data.quotes : [];
        visiblePreviewCount = Math.max(2, Math.min(visiblePreviewCount, quotes.length));
        renderPreview();
        renderQuotesList();
        resetQuoteForm();
        showQuotesAlert("Hecho", isEditing ? "Cita actualizada correctamente." : "Cita añadida correctamente.", "success");
        setModalMode(isEditing ? "list" : "add");
      })
      .catch(error => {
        showQuotesAlert("Error", error.message || "No se pudo guardar la cita.", "error");
      });
  }

  function deleteQuote(idCita) {
    const body = new URLSearchParams();
    body.set("idCita", idCita);

    fetch("/favoriteQuotes/delete", {
      method: "POST",
      headers: {
        "Content-Type": "application/x-www-form-urlencoded; charset=UTF-8",
        [csrfHeader]: csrfToken
      },
      body: body.toString()
    })
      .then(async response => {
        let data = {};
        try {
          data = await response.json();
        } catch (error) {
          data = {};
        }

        if (!response.ok) {
          throw new Error(data.message || `HTTP ${response.status}`);
        }

        return data;
      })
      .then(data => {
        if (!data.success) {
          throw new Error(data.message || "No se pudo eliminar la cita.");
        }

        quotes = Array.isArray(data.quotes) ? data.quotes : [];
        visiblePreviewCount = Math.max(2, Math.min(visiblePreviewCount, quotes.length || 2));
        renderPreview();
        renderQuotesList();
        resetQuoteForm();
        setModalMode("list");
      })
      .catch(error => {
        showQuotesAlert("Error", error.message || "No se pudo eliminar la cita.", "error");
      });
  }

  function confirmDeleteQuote(quote) {
    if (typeof Swal === "undefined") {
      if (confirm("Seguro que quieres eliminar esta cita favorita?")) {
        deleteQuote(quote.idCita);
      }
      return;
    }

    Swal.fire({
      title: "Eliminar cita",
      text: "Seguro que quieres eliminar esta cita favorita?",
      icon: "warning",
      showCancelButton: true,
      confirmButtonText: "Si, eliminar",
      cancelButtonText: "Cancelar",
      heightAuto: false,
      customClass: {
        popup: "malva-popup",
        confirmButton: "malva-confirm-button",
        cancelButton: "review-privacy-cancel"
      }
    }).then(result => {
      if (result.isConfirmed) {
        deleteQuote(quote.idCita);
      }
    });
  }

  function resetQuoteForm() {
    quoteIdInput.value = "";
    quoteTextInput.value = "";
    quoteWorkInput.value = "";
    if (quotePublicInput) quotePublicInput.checked = false;
    setAuthorChoice("anonymous");
    updateAuthorOptionsVisibility();
    submitButton.textContent = "Agregar cita";
  }

  function openQuotesModal(mode) {
    modal.style.display = "block";
    modalOverlay.style.display = "block";
    setModalMode(mode);
    if (mode !== "list") {
      quoteTextInput.focus();
    }
  }

  function closeQuotesModal() {
    modal.style.display = "none";
    modalOverlay.style.display = "none";
    setModalMode("list");
    resetQuoteForm();
  }

  function setModalMode(mode) {
    modal.classList.toggle("favorite-quotes-modal--add", mode === "add");
    modal.classList.toggle("favorite-quotes-modal--list", mode === "list");
    modal.classList.toggle("favorite-quotes-modal--edit", mode === "edit");

    if (modalTitle) {
      modalTitle.textContent =
        mode === "add"
          ? "Añadir cita favorita"
          : mode === "edit"
            ? "Editar cita favorita"
            : "Mis citas favoritas";
    }
  }

  function showQuotesAlert(title, text, icon) {
    if (typeof Swal !== "undefined") {
      Swal.fire({
        title,
        text,
        icon,
        confirmButtonText: "OK",
        heightAuto: false,
        customClass: {
          popup: "malva-popup",
          confirmButton: "malva-confirm-button"
        }
      });
      return;
    }

    alert(text);
  }

  function getAuthorChoice() {
    return form.querySelector('input[name="favoriteQuoteAuthor"]:checked')?.value || "anonymous";
  }

  function setAuthorChoice(value) {
    const input = form.querySelector(`input[name="favoriteQuoteAuthor"][value="${value}"]`);
    if (input) input.checked = true;
  }

  function updateAuthorOptionsVisibility() {
    if (!quoteAuthorOptions) {
      return;
    }

    const isPublic = Boolean(quotePublicInput?.checked);
    quoteAuthorOptions.hidden = !isPublic;
    quoteAuthorOptions.setAttribute("aria-hidden", String(!isPublic));

    if (!isPublic) {
      setAuthorChoice("anonymous");
    }
  }

  function escapeHtml(value) {
    const div = document.createElement("div");
    div.textContent = value || "";
    return div.innerHTML;
  }
});
