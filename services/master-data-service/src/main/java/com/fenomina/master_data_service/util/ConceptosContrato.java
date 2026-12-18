package com.fenomina.master_data_service.util;

import java.util.Set;

public final class ConceptosContrato {

    public static final Set<String> PERMITIDOS = Set.of(
            "Otros pagos que constituyen salario",
            "Otros pagos que no constituyen salario permanente",
            "Retención en la fuente"
    );

    private ConceptosContrato() {}
}