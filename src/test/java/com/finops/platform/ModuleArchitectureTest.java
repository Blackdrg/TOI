package com.finops.platform;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

@AnalyzeClasses(
        packages = "com.finops.platform",
        importOptions = ImportOption.DoNotIncludeTests.class)
class ModuleArchitectureTest {

    @ArchTest
    static final ArchRule commonDoesNotDependOnDomainModules =
            noClasses().that().resideInAPackage("..common..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "..referencedata..", "..ledger..", "..audit..", "..workflow..", "..security..",
                            "..dataquality..", "..reconciliation..", "..risk..", "..surveillance..",
                            "..execution..", "..connectors..");

    @ArchTest
    static final ArchRule auditDoesNotDependOnDomainModules =
            noClasses().that().resideInAPackage("..audit..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "..ledger..", "..workflow..", "..dataquality..", "..reconciliation..",
                            "..risk..", "..surveillance..", "..execution..", "..connectors..");

    @ArchTest
    static final ArchRule connectorsDoNotDependOnDomainModules =
            noClasses().that().resideInAPackage("..connectors..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "..referencedata..", "..ledger..", "..workflow..", "..dataquality..",
                            "..reconciliation..", "..risk..", "..surveillance..", "..execution..");

    @ArchTest
    static final ArchRule referenceDataDoesNotDependOnDownstreamModules =
            noClasses().that().resideInAPackage("..referencedata..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "..ledger..", "..workflow..", "..dataquality..", "..reconciliation..",
                            "..risk..", "..surveillance..", "..execution..", "..connectors..");

    @ArchTest
    static final ArchRule workflowDoesNotDependOnTradingOrRiskModules =
            noClasses().that().resideInAPackage("..workflow..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "..ledger..", "..reconciliation..", "..risk..", "..surveillance..", "..execution..");

    @ArchTest
    static final ArchRule dataQualityDoesNotDependOnTradingOrRiskModules =
            noClasses().that().resideInAPackage("..dataquality..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "..ledger..", "..workflow..", "..reconciliation..",
                            "..risk..", "..surveillance..", "..execution..");

    @ArchTest
    static final ArchRule riskAndSurveillanceDoNotDependOnExecution =
            noClasses().that().resideInAnyPackage("..risk..", "..surveillance..")
                    .should().dependOnClassesThat().resideInAnyPackage("..execution..");
}
