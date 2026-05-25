package com.bancx.lending.architecture;

import com.bancx.lending.LendingApplication;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;
import org.springframework.modulith.docs.Documenter;

class ArchitectureTest {

  private static final ApplicationModules MODULES = ApplicationModules.of(LendingApplication.class);

  @Test
  @DisplayName("Spring Modulith verifies the module graph (no cycles, named-interface compliance)")
  void verifiesModuleStructure() {
    MODULES.verify();
  }

  @Test
  @DisplayName("Module documentation generates without error (PlantUML + Asciidoc canvas)")
  void writeModuleDocumentation() {
    new Documenter(MODULES).writeDocumentation().writeIndividualModulesAsPlantUml();
  }
}
