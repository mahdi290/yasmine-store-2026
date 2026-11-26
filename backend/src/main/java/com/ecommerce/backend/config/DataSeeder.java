package com.ecommerce.backend.config;

import com.ecommerce.backend.model.Category;
import com.ecommerce.backend.model.Product;
import com.ecommerce.backend.model.ProductVariant;
import com.ecommerce.backend.model.QuantityDiscountRule;
import com.ecommerce.backend.model.User;
import com.ecommerce.backend.repository.CategoryRepository;
import com.ecommerce.backend.repository.ProductRepository;
import com.ecommerce.backend.repository.QuantityDiscountRuleRepository;
import com.ecommerce.backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class DataSeeder implements CommandLineRunner {

    private static final String IMAGES_BASE = "https://yasmine-store.pages.dev/products/";

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final QuantityDiscountRuleRepository discountRuleRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    // Identifiants admin lus depuis les variables d'environnement ADMIN_EMAIL / ADMIN_PASSWORD
    @Value("${app.admin.email}")
    private String adminEmail;

    @Value("${app.admin.password}")
    private String adminPassword;

    @Override
    @Transactional
    public void run(String... args) {
        if (adminPassword == null || adminPassword.length() < 12) {
            throw new IllegalStateException("ADMIN_PASSWORD doit contenir au moins 12 caractères.");
        }
        seedAdmin();
        // Base neuve (aucune catégorie) : on crée la catégorie "Hauts" et le produit de départ.
        // Ensuite, tout se gère depuis le tableau de bord admin.
        if (categoryRepository.count() == 0) {
            seedCatalog();
        }
    }

    // Crée l'admin, ou synchronise son mot de passe avec ADMIN_PASSWORD
    private void seedAdmin() {
        Optional<User> existingAdmin = userRepository.findByEmail(adminEmail);
        if (existingAdmin.isEmpty()) {
            userRepository.save(User.builder()
                    .firstname("Admin")
                    .lastname("Yasmina")
                    .email(adminEmail)
                    .password(passwordEncoder.encode(adminPassword))
                    .role("ADMIN")
                    .build());
            System.out.println(">>> Admin créé : " + adminEmail);
        } else if (!passwordEncoder.matches(adminPassword, existingAdmin.get().getPassword())) {
            User admin = existingAdmin.get();
            admin.setPassword(passwordEncoder.encode(adminPassword));
            admin.setRole("ADMIN");
            userRepository.save(admin);
            System.out.println(">>> Mot de passe admin mis à jour depuis ADMIN_PASSWORD");
        }
    }

    private void seedCatalog() {
        Category hauts = categoryRepository.save(Category.builder()
                .name("Hauts")
                .department("Femme")
                .build());

        Product product = Product.builder()
                .name("Hauts Rayés")
                .description("Craquez pour l'indispensable de la mi-saison avec notre top en maille côtelée à rayures. "
                        + "Alliant confort et élégance, il s'associe facilement à toutes vos tenues.")
                .price(new BigDecimal("30.00"))
                .brand("Yasmina Store")
                .category(hauts)
                .department("FEMME")
                .imageUrl(IMAGES_BASE + "hauts-rayes-rouge.jpg")
                .stock(0)
                .build();
        product.getVariants().add(variant(product, "Hauts Blanc", "#4F6D8F", "hauts-rayes-blanc.jpg"));
        product.getVariants().add(variant(product, "Hauts Rouge", "#8B1E2D", "hauts-rayes-rouge.jpg"));
        product.syncStockFromVariants();
        productRepository.save(product);

        // "2 pour 50 DT au lieu de 60 DT" : -16,67 % dès 2 hauts, couleurs mélangées
        discountRuleRepository.save(QuantityDiscountRule.builder()
                .label("2 pour 50 DT au lieu de 60 DT")
                .minQuantity(2)
                .percent(new BigDecimal("16.67"))
                .scope(QuantityDiscountRule.SCOPE_CATEGORY)
                .categoryId(hauts.getId())
                .build());

        System.out.println(">>> Catalogue initial créé : catégorie Hauts + produit Hauts Rayés");
    }

    private ProductVariant variant(Product product, String colorName, String colorHex, String image) {
        Map<String, Integer> sizes = new HashMap<>();
        for (String size : List.of("S", "M", "L", "XL")) {
            sizes.put(size, 5);
        }
        ProductVariant v = ProductVariant.builder()
                .product(product)
                .colorName(colorName)
                .colorHex(colorHex)
                .sizeStocks(sizes)
                .build();
        v.setImages(List.of(IMAGES_BASE + image));
        return v;
    }
}
