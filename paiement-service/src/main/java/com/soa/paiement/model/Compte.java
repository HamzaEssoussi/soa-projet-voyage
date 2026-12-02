package com.soa.paiement.model;

import java.math.BigDecimal;

public record Compte(String numero, BigDecimal solde) {}
