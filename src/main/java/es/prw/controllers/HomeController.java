package es.prw.controllers;

import java.security.Principal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Comparator;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import es.prw.dao.MySqlConnection;
import es.prw.models.FavoriteQuote;
import es.prw.models.User;
import es.prw.repositories.FavoriteQuoteRepository;
import es.prw.repositories.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Controller
public class HomeController {

    private static final String DEFAULT_PROFILE_IMAGE = User.DEFAULT_PROFILE_IMAGE;
    private static final String DEFAULT_COVER_IMAGE = User.DEFAULT_COVER_IMAGE;
    private static final int MAX_PROFILE_IMAGE_LENGTH = 700_000;
    private static final int MAX_COVER_IMAGE_LENGTH = 5_000_000;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private FavoriteQuoteRepository favoriteQuoteRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @GetMapping("/")
    public String root() {
        return "redirect:/home";
    }

    @GetMapping("/home")
    public String home(Model model, Principal principal) {
        if (principal != null) {
            String username = principal.getName();
            model.addAttribute("username", username);
            User user = userRepository.findByNombreUsuario(username);
            model.addAttribute("readingGoal", user != null ? user.getDesafioLectura() : 10);
            model.addAttribute("favoriteQuotesPreview", user != null ? getQuotePreview(user) : List.of());
            model.addAttribute("profileImage", resolveProfileImage(user));
            model.addAttribute("coverImage", resolveCoverImage(user));
        } else {
            model.addAttribute("username", "Invitado");
            model.addAttribute("readingGoal", 10);
            model.addAttribute("favoriteQuotesPreview", List.of());
            model.addAttribute("profileImage", DEFAULT_PROFILE_IMAGE);
            model.addAttribute("coverImage", DEFAULT_COVER_IMAGE);
        }
        return "home"; // Se renderiza home.html en src/main/resources/templates
    }

    @PostMapping("/profileImage")
    @ResponseBody
    public Map<String, Object> updateProfileImage(
            @RequestBody Map<String, String> payload,
            Principal principal) {
        Map<String, Object> response = new HashMap<>();
        User user = getAuthenticatedUser(principal);

        if (user == null) {
            response.put("success", false);
            response.put("message", "Usuario no autenticado.");
            return response;
        }

        String normalizedImage = normalizeProfileImage(payload.get("profileImage"));
        if (normalizedImage.isEmpty()) {
            response.put("success", false);
            response.put("message", "Imagen de perfil no valida.");
            return response;
        }

        user.setProfileImage(normalizedImage);
        userRepository.save(user);

        response.put("success", true);
        response.put("profileImage", normalizedImage);
        return response;
    }

    @PostMapping("/coverImage")
    @ResponseBody
    public Map<String, Object> updateCoverImage(
            @RequestBody Map<String, String> payload,
            Principal principal) {
        Map<String, Object> response = new HashMap<>();
        User user = getAuthenticatedUser(principal);

        if (user == null) {
            response.put("success", false);
            response.put("message", "Usuario no autenticado.");
            return response;
        }

        String normalizedImage = normalizeCoverProfileImage(payload.get("coverImage"));
        if (normalizedImage.isEmpty()) {
            response.put("success", false);
            response.put("message", "Imagen de portada no valida.");
            return response;
        }

        user.setCoverImage(normalizedImage);
        userRepository.save(user);

        response.put("success", true);
        response.put("coverImage", normalizedImage);
        return response;
    }

    @GetMapping("/favoriteQuotes")
    @ResponseBody
    public Map<String, Object> getFavoriteQuotes(Principal principal) {
        Map<String, Object> response = new HashMap<>();
        User user = getAuthenticatedUser(principal);

        if (user == null) {
            response.put("success", false);
            response.put("quotes", new ArrayList<>());
            return response;
        }

        try {
            ensureFavoriteQuotePrivacyColumns();
            response.put("success", true);
            response.put("quotes", mapQuotes(getQuotesForDisplay(user)));
        } catch (DataAccessException e) {
            response.put("success", false);
            response.put("quotes", new ArrayList<>());
            response.put("message", "No se pudieron cargar las citas favoritas.");
        }
        response.put("quoteNamePublic", user.isQuoteNamePublic());
        response.put("username", user.getNombreUsuario());
        return response;
    }

    @PostMapping("/quotePrivacy")
    @ResponseBody
    public Map<String, Object> updateQuotePrivacy(
            @RequestParam("quoteNamePublic") boolean quoteNamePublic,
            Principal principal) {
        Map<String, Object> response = new HashMap<>();
        User user = getAuthenticatedUser(principal);

        if (user == null) {
            response.put("success", false);
            response.put("message", "Usuario no autenticado.");
            return response;
        }

        user.setQuoteNamePublic(quoteNamePublic);
        userRepository.save(user);

        response.put("success", true);
        response.put("quoteNamePublic", user.isQuoteNamePublic());
        response.put("username", user.getNombreUsuario());
        return response;
    }

    @PostMapping("/favoriteQuotes")
    @ResponseBody
    public Map<String, Object> createFavoriteQuote(
            @RequestParam("texto") String texto,
            @RequestParam("obra") String obra,
            @RequestParam(value = "publicInLibriaToday", defaultValue = "false") boolean publicInLibriaToday,
            @RequestParam(value = "publishName", defaultValue = "false") boolean publishName,
            Principal principal) {
        Map<String, Object> response = new HashMap<>();
        User user = getAuthenticatedUser(principal);

        if (user == null) {
            response.put("success", false);
            response.put("message", "Usuario no autenticado.");
            return response;
        }

        String normalizedText = normalizeQuoteText(texto);
        String normalizedWork = normalizeWork(obra);
        if (normalizedText.isEmpty() || normalizedWork.isEmpty()) {
            response.put("success", false);
            response.put("message", "La cita y la obra son obligatorias.");
            return response;
        }

        try {
            ensureFavoriteQuotePrivacyColumns();
            int nextOrder = favoriteQuoteRepository.findByIdUsuarioOrderByOrdenVisualAscIdCitaAsc(user.getIdUsuario()).size();
            favoriteQuoteRepository.save(new FavoriteQuote(
                    user.getIdUsuario(),
                    normalizedText,
                    normalizedWork,
                    nextOrder,
                    publicInLibriaToday,
                    publicInLibriaToday && publishName));
        } catch (DataAccessException e) {
            response.put("success", false);
            response.put("message", "No se pudo guardar la cita. Revisa que la base de datos este actualizada.");
            return response;
        }

        response.put("success", true);
        response.put("quotes", mapQuotes(getQuotesForDisplay(user)));
        return response;
    }

    @PostMapping("/favoriteQuotes/update")
    @ResponseBody
    public Map<String, Object> updateFavoriteQuote(
            @RequestParam("idCita") int idCita,
            @RequestParam("texto") String texto,
            @RequestParam("obra") String obra,
            @RequestParam(value = "publicInLibriaToday", defaultValue = "false") boolean publicInLibriaToday,
            @RequestParam(value = "publishName", defaultValue = "false") boolean publishName,
            Principal principal) {
        Map<String, Object> response = new HashMap<>();
        User user = getAuthenticatedUser(principal);

        if (user == null) {
            response.put("success", false);
            response.put("message", "Usuario no autenticado.");
            return response;
        }

        String normalizedText = normalizeQuoteText(texto);
        String normalizedWork = normalizeWork(obra);
        if (normalizedText.isEmpty() || normalizedWork.isEmpty()) {
            response.put("success", false);
            response.put("message", "La cita y la obra son obligatorias.");
            return response;
        }

        try {
            ensureFavoriteQuotePrivacyColumns();
            FavoriteQuote quote = favoriteQuoteRepository.findById(idCita).orElse(null);
            if (quote == null || user.getIdUsuario() != quote.getIdUsuario()) {
                response.put("success", false);
                response.put("message", "Cita no encontrada.");
                return response;
            }

            quote.setTexto(normalizedText);
            quote.setObra(normalizedWork);
            quote.setPublicInLibriaToday(publicInLibriaToday);
            quote.setPublishName(publicInLibriaToday && publishName);
            favoriteQuoteRepository.save(quote);
        } catch (DataAccessException e) {
            response.put("success", false);
            response.put("message", "No se pudo actualizar la cita. Revisa que la base de datos este actualizada.");
            return response;
        }

        response.put("success", true);
        response.put("quotes", mapQuotes(getQuotesForDisplay(user)));
        return response;
    }

    @PostMapping("/favoriteQuotes/delete")
    @ResponseBody
    public Map<String, Object> deleteFavoriteQuote(
            @RequestParam("idCita") int idCita,
            Principal principal) {
        Map<String, Object> response = new HashMap<>();
        User user = getAuthenticatedUser(principal);

        if (user == null) {
            response.put("success", false);
            response.put("message", "Usuario no autenticado.");
            return response;
        }

        FavoriteQuote quote;
        try {
            ensureFavoriteQuotePrivacyColumns();
            quote = favoriteQuoteRepository.findById(idCita).orElse(null);
            if (quote == null || user.getIdUsuario() != quote.getIdUsuario()) {
                response.put("success", false);
                response.put("message", "Cita no encontrada.");
                return response;
            }
        } catch (DataAccessException e) {
            response.put("success", false);
            response.put("message", "No se pudo eliminar la cita. Revisa que la base de datos este actualizada.");
            return response;
        }

        favoriteQuoteRepository.delete(quote);
        reorderQuotes(user.getIdUsuario());

        response.put("success", true);
        response.put("quotes", mapQuotes(getQuotesForDisplay(user)));
        return response;
    }

    @GetMapping("/readingGoal")
    @ResponseBody
    public Map<String, Object> getReadingGoal(Principal principal) {
        Map<String, Object> response = new HashMap<>();

        if (principal == null) {
            response.put("success", false);
            response.put("goal", 10);
            return response;
        }

        User user = userRepository.findByNombreUsuario(principal.getName());
        response.put("success", user != null);
        response.put("goal", user != null ? user.getDesafioLectura() : 10);
        return response;
    }

    @PostMapping("/readingGoal")
    @ResponseBody
    public Map<String, Object> updateReadingGoal(@RequestParam("goal") int goal, Principal principal) {
        Map<String, Object> response = new HashMap<>();

        if (principal == null) {
            response.put("success", false);
            response.put("message", "Usuario no autenticado.");
            return response;
        }

        User user = userRepository.findByNombreUsuario(principal.getName());
        if (user == null) {
            response.put("success", false);
            response.put("message", "Usuario no encontrado.");
            return response;
        }

        int normalizedGoal = Math.max(1, Math.min(goal, 999));
        user.setDesafioLectura(normalizedGoal);
        userRepository.save(user);

        response.put("success", true);
        response.put("goal", normalizedGoal);
        return response;
    }

    @GetMapping("/explora")
    public String getExplora(Model model, Principal principal) {
        User user = getAuthenticatedUser(principal);
        if (user != null) {
            model.addAttribute("username", user.getNombreUsuario());
            model.addAttribute("quoteNamePublic", user.isQuoteNamePublic());
        }
        model.addAttribute("currentReads", getCommunityCurrentReads(10));
        model.addAttribute("favoriteBooks", getCommunityFavoriteBooks(8));
        model.addAttribute("completedBooks", getCommunityCompletedHighlights(8));
        model.addAttribute("communityQuotes", getCommunityQuotes(24));
        model.addAttribute("libriaPulse", getLibriaPulseStats());
        return "explora";
    }

    @GetMapping("/comunidades")
    public String getComunidades() {
        return "comunidades"; // Renderiza comunidades.html
    }

    private User getAuthenticatedUser(Principal principal) {
        if (principal == null) {
            return null;
        }
        return userRepository.findByNombreUsuario(principal.getName());
    }

    private void ensureFavoriteQuotePrivacyColumns() {
        addColumnIfMissing("citasfavoritas", "public_in_libria_today", "BIT DEFAULT 1");
        addColumnIfMissing("citasfavoritas", "publish_name", "BIT DEFAULT 0");
        jdbcTemplate.update("UPDATE citasfavoritas SET public_in_libria_today = 1 WHERE public_in_libria_today IS NULL");
        jdbcTemplate.update("UPDATE citasfavoritas SET publish_name = 0 WHERE publish_name IS NULL");
    }

    private void addColumnIfMissing(String tableName, String columnName, String definition) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.COLUMNS "
                        + "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ? AND COLUMN_NAME = ?",
                Integer.class,
                tableName,
                columnName);

        if (count == null || count == 0) {
            jdbcTemplate.execute("ALTER TABLE " + tableName + " ADD COLUMN " + columnName + " " + definition);
        }
    }

    private String resolveProfileImage(User user) {
        if (user == null || user.getProfileImage() == null || user.getProfileImage().isBlank()) {
            return DEFAULT_PROFILE_IMAGE;
        }
        return user.getProfileImage();
    }

    private String resolveCoverImage(User user) {
        if (user == null || user.getCoverImage() == null || user.getCoverImage().isBlank()) {
            return DEFAULT_COVER_IMAGE;
        }
        String normalizedCover = normalizeCoverProfileImage(user.getCoverImage());
        return normalizedCover.isEmpty() ? DEFAULT_COVER_IMAGE : normalizedCover;
    }

    private String normalizeProfileImage(String profileImage) {
        if (profileImage == null) {
            return "";
        }

        String trimmedImage = profileImage.trim();
        if (trimmedImage.length() > MAX_PROFILE_IMAGE_LENGTH) {
            return "";
        }

        if (trimmedImage.startsWith("images/perfil/") || trimmedImage.startsWith("/images/perfil/")) {
            return trimmedImage.startsWith("/") ? trimmedImage.substring(1) : trimmedImage;
        }

        int profilePathIndex = trimmedImage.indexOf("/images/perfil/");
        if (profilePathIndex >= 0) {
            return trimmedImage.substring(profilePathIndex + 1);
        }

        if (trimmedImage.startsWith("data:image/jpeg;base64,")
                || trimmedImage.startsWith("data:image/png;base64,")
                || trimmedImage.startsWith("data:image/webp;base64,")
                || trimmedImage.startsWith("data:image/gif;base64,")) {
            return trimmedImage;
        }

        return "";
    }

    private String normalizeCoverProfileImage(String coverImage) {
        if (coverImage == null) {
            return "";
        }

        String trimmedImage = coverImage.trim();
        if (trimmedImage.length() > MAX_COVER_IMAGE_LENGTH) {
            return "";
        }

        if (trimmedImage.startsWith("images/header/") || trimmedImage.startsWith("/images/header/")) {
            return trimmedImage.startsWith("/") ? trimmedImage : "/" + trimmedImage;
        }

        int coverPathIndex = trimmedImage.indexOf("/images/header/");
        if (coverPathIndex >= 0) {
            return trimmedImage.substring(coverPathIndex);
        }

        if (trimmedImage.startsWith("data:image/jpeg;base64,")
                || trimmedImage.startsWith("data:image/png;base64,")
                || trimmedImage.startsWith("data:image/webp;base64,")
                || trimmedImage.startsWith("data:image/gif;base64,")) {
            return trimmedImage;
        }

        return "";
    }

    private List<FavoriteQuote> getQuotePreview(User user) {
        return getQuotesForDisplay(user).stream().limit(2).toList();
    }

    private List<FavoriteQuote> getQuotesForDisplay(User user) {
        return favoriteQuoteRepository.findByIdUsuarioOrderByOrdenVisualDescIdCitaDesc(user.getIdUsuario())
                .stream()
                .sorted(Comparator.comparing(FavoriteQuote::getIdCita, Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();
    }

    private List<Map<String, Object>> mapQuotes(List<FavoriteQuote> quotes) {
        List<Map<String, Object>> mapped = new ArrayList<>();
        for (FavoriteQuote quote : quotes) {
            Map<String, Object> item = new HashMap<>();
            item.put("idCita", quote.getIdCita());
            item.put("texto", quote.getTexto());
            item.put("obra", quote.getObra());
            item.put("publicInLibriaToday", quote.isPublicInLibriaToday());
            item.put("publishName", quote.isPublishName());
            mapped.add(item);
        }
        return mapped;
    }

    private void reorderQuotes(int idUsuario) {
        List<FavoriteQuote> quotes = favoriteQuoteRepository.findByIdUsuarioOrderByOrdenVisualAscIdCitaAsc(idUsuario);
        for (int i = 0; i < quotes.size(); i++) {
            quotes.get(i).setOrdenVisual(i);
        }
        favoriteQuoteRepository.saveAll(quotes);
    }

    private List<CommunityBookSummary> getCommunityCurrentReads(int limit) {
        String sql = "SELECT l.idLibro, l.titulo, l.autor, l.cover_image, " +
                "COUNT(DISTINCT rl.idUsuario) AS totalLectores, " +
                "MAX(COALESCE(rl.fechaInicio, rl.fechaFin)) AS actividad " +
                "FROM registrolectura rl " +
                "JOIN libros l ON rl.idLibro = l.idLibro " +
                "WHERE rl.estadoLectura = 'En progreso' " +
                "GROUP BY l.idLibro, l.titulo, l.autor, l.cover_image " +
                "ORDER BY actividad DESC, totalLectores DESC, l.idLibro DESC " +
                "LIMIT ?";
        return getAggregatedCommunityBooks(sql, limit, "current");
    }

    private List<CommunityBookSummary> getCommunityFavoriteBooks(int limit) {
        String sql = "SELECT l.idLibro, l.titulo, l.autor, l.cover_image, " +
                "COUNT(DISTINCT rl.idUsuario) AS totalLectores, " +
                "MAX(COALESCE(rl.fechaFin, rl.fechaInicio)) AS actividad " +
                "FROM registrolectura rl " +
                "JOIN libros l ON rl.idLibro = l.idLibro " +
                "WHERE rl.estadoLectura = 'Completado' AND rl.puntuacion = 5 " +
                "GROUP BY l.idLibro, l.titulo, l.autor, l.cover_image " +
                "ORDER BY totalLectores DESC, actividad DESC, l.idLibro DESC " +
                "LIMIT ?";
        return getAggregatedCommunityBooks(sql, limit, "favorite");
    }

    private List<CommunityBookSummary> getCommunityCompletedHighlights(int limit) {
        String sql = "SELECT l.idLibro, l.titulo, l.autor, l.cover_image, " +
                "COUNT(DISTINCT rl.idUsuario) AS totalLectores, " +
                "MAX(COALESCE(rl.fechaFin, rl.fechaInicio)) AS actividad " +
                "FROM registrolectura rl " +
                "JOIN libros l ON rl.idLibro = l.idLibro " +
                "WHERE rl.estadoLectura = 'Completado' " +
                "AND rl.puntuacion IS NOT NULL AND rl.puntuacion < 5 " +
                "AND rl.resenia IS NOT NULL AND TRIM(rl.resenia) <> '' " +
                "GROUP BY l.idLibro, l.titulo, l.autor, l.cover_image " +
                "ORDER BY actividad DESC, totalLectores DESC, l.idLibro DESC " +
                "LIMIT ?";
        return getAggregatedCommunityBooks(sql, limit, "completed");
    }

    private List<CommunityBookSummary> getAggregatedCommunityBooks(String sql, int limit, String type) {
        List<CommunityBookSummary> books = new ArrayList<>();

        try (MySqlConnection db = new MySqlConnection()) {
            db.open();
            Connection connection = db.connection;

            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                ps.setInt(1, limit);

                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        int totalLectores = rs.getInt("totalLectores");
                        books.add(new CommunityBookSummary(
                                rs.getInt("idLibro"),
                                rs.getString("titulo"),
                                rs.getString("autor"),
                                normalizeCover(rs.getString("cover_image")),
                                buildCommunityMicrocopy(type, totalLectores),
                                totalLectores));
                    }
                }
            }
        } catch (SQLException e) {
            System.out.println("Error al cargar libros agregados de comunidad: " + e.getMessage());
        }

        return books;
    }

    private String buildCommunityMicrocopy(String type, int totalLectores) {
        if ("current".equals(type)) {
            return totalLectores <= 1
                    ? "Alguien lo esta leyendo ahora"
                    : totalLectores + " lectores lo estan leyendo ahora";
        }

        if ("favorite".equals(type)) {
            return totalLectores <= 1
                    ? "1 lector lo puntuó con 5 estrellas"
                    : totalLectores + " lectores lo puntuaron con 5 estrellas";
        }

        return totalLectores <= 1
                ? "1 reseña compartida"
                : totalLectores + " reseñas compartidas";
    }

    private List<Map<String, Object>> getCommunityQuotes(int limit) {
        List<Map<String, Object>> quotes = new ArrayList<>();
        try {
            ensureFavoriteQuotePrivacyColumns();
            favoriteQuoteRepository.findByPublicInLibriaTodayTrueOrderByIdCitaDesc()
                    .stream()
                    .limit(limit)
                    .forEach(quote -> {
                        Map<String, Object> item = new HashMap<>();
                        item.put("texto", quote.getTexto());
                        item.put("obra", quote.getObra());
                        User quoteUser = userRepository.findById(quote.getIdUsuario()).orElse(null);
                        item.put("usuario", quoteUser != null && quote.isPublishName()
                                ? quoteUser.getNombreUsuario()
                                : "Anónimo");
                        item.put("microcopy", quotes.size() % 2 == 0
                                ? "Guardada por un lector"
                                : "Una frase que merece quedarse");
                        quotes.add(item);
                    });
        } catch (DataAccessException e) {
            System.out.println("Error al cargar citas de comunidad: " + e.getMessage());
        }
        return quotes;
    }

    private LibriaPulseStats getLibriaPulseStats() {
        return new LibriaPulseStats(
                countRegistroLectura("SELECT COUNT(*) FROM registrolectura WHERE estadoLectura = 'En progreso'"),
                countRegistroLectura("SELECT COUNT(*) FROM registrolectura WHERE estadoLectura = 'Completado'"),
                countRegistroLectura("SELECT COUNT(*) FROM registrolectura WHERE estadoLectura = 'Completado' AND puntuacion = 5"),
                countPublicFavoriteQuotes());
    }

    private int countPublicFavoriteQuotes() {
        try {
            ensureFavoriteQuotePrivacyColumns();
            return Math.toIntExact(favoriteQuoteRepository.countByPublicInLibriaTodayTrue());
        } catch (DataAccessException e) {
            System.out.println("Error al contar citas publicas de Libria: " + e.getMessage());
            return 0;
        }
    }

    private int countRegistroLectura(String sql) {
        try (MySqlConnection db = new MySqlConnection()) {
            db.open();
            Connection connection = db.connection;
            try (PreparedStatement ps = connection.prepareStatement(sql);
                    ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt(1);
                }
            }
        } catch (SQLException e) {
            System.out.println("Error al contar actividad de Libria: " + e.getMessage());
        }
        return 0;
    }

    private String normalizeCover(String coverImage) {
        return coverImage == null || coverImage.isBlank() ? "/images/portadaLibro.jpg" : coverImage;
    }

    private String normalizeQuoteText(String texto) {
        if (texto == null) {
            return "";
        }
        return texto.trim().replaceAll("\\s+", " ");
    }

    private String normalizeWork(String obra) {
        if (obra == null) {
            return "";
        }
        return obra.trim().replaceAll("\\s+", " ");
    }

    private static class CommunityBookSummary {
        private final int idLibro;
        private final String titulo;
        private final String autor;
        private final String coverImage;
        private final String microcopy;
        private final int totalLectores;

        private CommunityBookSummary(int idLibro, String titulo, String autor, String coverImage, String microcopy,
                int totalLectores) {
            this.idLibro = idLibro;
            this.titulo = titulo;
            this.autor = autor;
            this.coverImage = coverImage;
            this.microcopy = microcopy;
            this.totalLectores = totalLectores;
        }

        public int getIdLibro() {
            return idLibro;
        }

        public String getTitulo() {
            return titulo;
        }

        public String getAutor() {
            return autor;
        }

        public String getCoverImage() {
            return coverImage;
        }

        public String getMicrocopy() {
            return microcopy;
        }

        public int getTotalLectores() {
            return totalLectores;
        }
    }

    private static class LibriaPulseStats {
        private final int readingNow;
        private final int completed;
        private final int favorites;
        private final int quotes;

        private LibriaPulseStats(int readingNow, int completed, int favorites, int quotes) {
            this.readingNow = readingNow;
            this.completed = completed;
            this.favorites = favorites;
            this.quotes = quotes;
        }

        public int getReadingNow() {
            return readingNow;
        }

        public int getCompleted() {
            return completed;
        }

        public int getFavorites() {
            return favorites;
        }

        public int getQuotes() {
            return quotes;
        }
    }

    @PostMapping("/logout")
    public String logout(HttpServletRequest request, HttpServletResponse response, Authentication authentication) {
        if (authentication != null) {
            new SecurityContextLogoutHandler().logout(request, response, authentication);
        }
        return "redirect:/logout"; // Redirige al login con parámetro de logout
    }
}
