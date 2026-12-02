package edu.bo.uyunidev.sale.project.modulith;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModule;
import org.springframework.modulith.core.ApplicationModules;

/** Each direct subpackage of the application package is an application module. */
class ModularityTests {

    private final ApplicationModules modules = ApplicationModules.of(SaleProjectModulithApplication.class);

    @Test
    void detectsOneModulePerGradleModule() {
        assertThat(modules.stream().map(ApplicationModule::getIdentifier).map(Object::toString))
                .containsExactlyInAnyOrder("security", "notification", "auth", "inventory", "order");
    }

    /** A module may use only the top-level package (its API) of another module, never its internals. */
    @Test
    void modulesUseOnlyTheApiOfOtherModules() {
        modules.verify();
    }
}
