package com.bga.facturacion_services.facturacion.infrastructure.pdf;

import com.bga.facturacion_services.facturacion.domain.Factura;
import com.lowagie.text.Document;

/** formato grafico del SIN. Cada documento sector tiene es propio. */
interface ModeloPdf {
    boolean admite(int codigoDocumentoSector);

    void escribir(Document documento, Factura factura, String cuf, String leyenda, String jsonEnvio) throws Exception;
}
