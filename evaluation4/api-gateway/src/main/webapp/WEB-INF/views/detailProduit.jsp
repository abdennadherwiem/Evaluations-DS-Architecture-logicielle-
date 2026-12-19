<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %><!DOCTYPE html><html lang="fr"><head><meta charset="UTF-8"><title>UniShop v4 - Détail produit</title><link rel="stylesheet" href="<%= request.getContextPath() %>/assets/style.css"></head><body><%@ include file="_entete.jspf" %>
<% Map<String, Object> p = (Map<String, Object>) request.getAttribute("produit"); boolean dispo = entier(p.get("stock")) > 0; %>
<main><a href="<%= ctx %>/produits">← Retour au catalogue</a>
<section class="detail"><span class="category"><%= esc(p.get("categorie")) %></span><h1><%= esc(p.get("nom")) %></h1>
<p><%= esc(p.get("description")) %></p><p class="price"><%= montant(p.get("prix")) %> TND</p><p>Stock disponible : <%= entier(p.get("stock")) %></p>
<% if (dispo) { %><a class="button" href="<%= ctx %>/commande?id=<%= entier(p.get("id")) %>">Commander</a><% } else { %><p>Produit indisponible.</p><% } %>
</section></main><footer>UniShop v4 — api-gateway · catalogue-service · commande-service · notification-service</footer></body></html>
