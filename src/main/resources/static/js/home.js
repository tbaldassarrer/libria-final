/* Funcionalidades relacionadas con el home */


// 🔄 Cargar todo al iniciar la página
document.addEventListener("DOMContentLoaded", function () {
    loadReviews();
    loadCurrentReading();
    loadLibrary();
    loadFavorites();

    const topBar = document.querySelector(".barra_superior");
    if (topBar) {
        const syncTopBarState = () => {
            topBar.classList.toggle("barra_superior--scrolled", window.scrollY > 24);
        };

        syncTopBarState();
        window.addEventListener("scroll", syncTopBarState, { passive: true });
    }
});

  
document.addEventListener("DOMContentLoaded", function () {
    const editBtn = document.getElementById("edit-bg-btn");
    const bgOptions = document.getElementById("bg-options");
    const closeBtn = document.querySelector(".close-header");
    const header = document.querySelector("header");
    const coverImageUpload = document.getElementById("coverImageUpload");
    const csrfToken = document.querySelector('meta[name="_csrf"]')?.content || "";
    const csrfHeader = document.querySelector('meta[name="_csrf_header"]')?.content || "X-CSRF-TOKEN";

    async function saveUserImage(endpoint, fieldName, imageValue) {
      const headers = {
        "Content-Type": "application/json"
      };

      if (csrfToken && csrfHeader) {
        headers[csrfHeader] = csrfToken;
      }

      const response = await fetch(endpoint, {
        method: "POST",
        headers,
        body: JSON.stringify({ [fieldName]: imageValue })
      });

      const data = await response.json().catch(() => ({}));
      if (!response.ok || !data.success) {
        throw new Error(data.message || "No se pudo guardar la imagen.");
      }

      return data[fieldName];
    }

    function resizeImage(file, maxSize, quality) {
      return new Promise((resolve, reject) => {
        if (!file.type.startsWith("image/") || file.type === "image/svg+xml") {
          reject(new Error("Selecciona una imagen valida."));
          return;
        }

        const reader = new FileReader();
        reader.onerror = () => reject(new Error("No se pudo leer la imagen."));
        reader.onload = () => {
          const image = new Image();
          image.onerror = () => reject(new Error("No se pudo cargar la imagen."));
          image.onload = () => {
            const scale = Math.min(1, maxSize / Math.max(image.width, image.height));
            const canvas = document.createElement("canvas");
            canvas.width = Math.max(1, Math.round(image.width * scale));
            canvas.height = Math.max(1, Math.round(image.height * scale));
            const context = canvas.getContext("2d");
            context.drawImage(image, 0, 0, canvas.width, canvas.height);
            resolve(canvas.toDataURL("image/jpeg", quality));
          };
          image.src = reader.result;
        };
        reader.readAsDataURL(file);
      });
    }

    function toCssImageUrl(imageValue) {
      return `url("${String(imageValue).replace(/"/g, '\\"')}")`;
    }

    async function applyCoverImage(coverImage) {
      if (!header) {
        return;
      }

      const previousImage = header.style.backgroundImage;
      const previousCoverVariable = header.style.getPropertyValue("--cover-image");
      header.style.setProperty("--cover-image", toCssImageUrl(coverImage));

      try {
        const savedImage = await saveUserImage("/coverImage", "coverImage", coverImage);
        header.style.setProperty("--cover-image", toCssImageUrl(savedImage));
        closeHeaderModal();
      } catch (error) {
        header.style.backgroundImage = previousImage;
        if (previousCoverVariable) {
          header.style.setProperty("--cover-image", previousCoverVariable);
        }
        if (typeof Swal !== "undefined") {
          Swal.fire({
            icon: "error",
            text: error.message,
            heightAuto: false
          });
        } else {
          alert(error.message);
        }
      }
    }
 
    // Mostrar/ocultar opciones de fondo
    editBtn.addEventListener("click", function () {
        bgOptions.style.display = bgOptions.style.display === "block" ? "none" : "block";
    });
 
    // Cambiar el fondo al hacer clic en una imagen
    const bgImages = document.querySelectorAll(".bg-option");
    bgImages.forEach((img) => {
        img.addEventListener("click", function () {
            applyCoverImage(this.dataset.coverSrc || this.getAttribute("src"));
        });
    });

    if (coverImageUpload) {
        coverImageUpload.addEventListener("change", async function () {
            const [file] = this.files || [];
            if (!file) {
                return;
            }

            try {
                const imageData = await resizeImage(file, 2200, 0.92);
                await applyCoverImage(imageData);
            } catch (error) {
                if (typeof Swal !== "undefined") {
                    Swal.fire({
                        icon: "error",
                        text: error.message,
                        heightAuto: false
                    });
                } else {
                    alert(error.message);
                }
            } finally {
                this.value = "";
            }
        });
    }
 
    // Cerrar el modal al hacer clic en la "x"
    closeBtn.addEventListener("click", closeHeaderModal);
 
    // Función para cerrar el modal
    function closeHeaderModal() {
      bgOptions.style.display = "none";
    }
 
    // Función para cambiar la sección visible
    function showSection(sectionId) {
        var sections = document.querySelectorAll(".content-section");
        sections.forEach(section => section.style.display = "none"); // Oculta todas las secciones
 
        var selectedSection = document.getElementById(sectionId);
        if (selectedSection) selectedSection.style.display = "block"; // Muestra la seleccionada
    }
    
 // ///////IMAGEN PERFIL////////////
    const editIcon = document.getElementById("editProfileIcon");
    const profileModal = document.getElementById("profileModal");
    const profileOptions = document.querySelectorAll(".profile-option");
    const profileImg = document.getElementById("profileImg");
    const profileImageUpload = document.getElementById("profileImageUpload");

    async function saveProfileImage(profileImage) {
      return saveUserImage("/profileImage", "profileImage", profileImage);
    }

    function resizeProfileImage(file) {
      return resizeImage(file, 320, 0.82);
    }

    async function applyProfileImage(profileImage) {
      const previousImage = profileImg.src;
      profileImg.src = profileImage;

      try {
        const savedImage = await saveProfileImage(profileImage);
        profileImg.src = savedImage;
        closeProfileModal();
      } catch (error) {
        profileImg.src = previousImage;
        if (typeof Swal !== "undefined") {
          Swal.fire({
            icon: "error",
            text: error.message,
            heightAuto: false
          });
        } else {
          alert(error.message);
        }
      }
    }
 
    if (editIcon) {
      editIcon.addEventListener("click", function () {
        console.log("🖊️ Editar imagen de perfil");
        profileModal.style.display = "block";
      });
    }
 
    profileOptions.forEach(option => {
      option.addEventListener("click", function () {
        applyProfileImage(this.getAttribute("src"));
      });
    });

    if (profileImageUpload) {
      profileImageUpload.addEventListener("change", async function () {
        const [file] = this.files || [];
        if (!file) {
          return;
        }

        try {
          const imageData = await resizeProfileImage(file);
          await applyProfileImage(imageData);
        } catch (error) {
          if (typeof Swal !== "undefined") {
            Swal.fire({
              icon: "error",
              text: error.message,
              heightAuto: false
            });
          } else {
            alert(error.message);
          }
        } finally {
          this.value = "";
        }
      });
    }
 
    window.closeProfileModal = function () {
      profileModal.style.display = "none";
    };
 
    window.addEventListener("click", function (event) {
      if (event.target === profileModal) {
        closeProfileModal();
      }
    });
 

  // Añadir eventos a los enlaces de navegación
  document.querySelectorAll(".right__col nav ul li a").forEach(link => {
    link.addEventListener("click", function (event) {
        event.preventDefault(); // Evita que el enlace recargue la página
        const sectionId = this.id.replace("-link", ""); // Extrae el ID de la sección
        showSection(sectionId);
    });
});

// Mostrar libros leídos por defecto
showSection("library");
document.getElementById("library-link")?.classList.add("active");

// Añadir clase 'active' a los enlaces de navegación
document.querySelectorAll(".right__col nav ul li a").forEach(link => {
    link.addEventListener("click", function (event) {
        event.preventDefault(); // Evita salto de página
        document.querySelectorAll(".right__col nav ul li a").forEach(l => l.classList.remove("active"));
        this.classList.add("active");
    });
});
    // Cargar datos al iniciar la página
    loadLibrary();
    loadUpcomingReads();
});
