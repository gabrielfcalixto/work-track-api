package br.com.gfctech.project_manager.arch;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.fields;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.GeneralCodingRules.NO_CLASSES_SHOULD_ACCESS_STANDARD_STREAMS;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RestController;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/**
 * Regras de arquitetura que rodam como teste. Se alguém (eu mesmo, daqui a 6 meses)
 * injetar repositório direto no controller, o build quebra.
 */
@AnalyzeClasses(packages = "br.com.gfctech.project_manager", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    @ArchTest
    static final ArchRule controllerNaoAcessaRepositorio = noClasses()
            .that().areAnnotatedWith(RestController.class)
            .should().dependOnClassesThat().haveSimpleNameEndingWith("Repository")
            .because("controller fala com service; regra de negócio e transação ficam no service");

    @ArchTest
    static final ArchRule entidadeNaoDependeDeService = noClasses()
            .that().resideInAPackage("..entity..")
            .should().dependOnClassesThat().resideInAnyPackage("..service..", "..controller..");

    @ArchTest
    static final ArchRule semInjecaoPorCampo = fields()
            .should().notBeAnnotatedWith(Autowired.class)
            .because("injeção pelo construtor deixa a dependência explícita e facilita teste");

    @ArchTest
    static final ArchRule semSystemOut = NO_CLASSES_SHOULD_ACCESS_STANDARD_STREAMS;

    @ArchTest
    static final ArchRule nfseNaoConheceFaturamento = noClasses()
            .that().resideInAPackage("..nfse..")
            .should().dependOnClassesThat().resideInAPackage("..billing..")
            .because("o gateway de NFS-e é uma porta de saída; quem conhece a fatura é o billing");

    @ArchTest
    static final ArchRule controllersTerminamComController = classes()
            .that().areAnnotatedWith(RestController.class)
            .should().haveSimpleNameEndingWith("Controller");
}
