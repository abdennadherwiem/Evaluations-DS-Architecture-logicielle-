<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %><!DOCTYPE html><html lang="fr"><head><meta charset="UTF-8"><title>UniShop v4 - Commander</title><link rel="stylesheet" href="<%= request.getContextPath() %>/assets/style.css"></head><body><%@ include file="_entete.jspf" %>
<% Map<String, Object> p = (Map<String, Object>) request.getAttribute("produit"); String erreur = (String) request.getAttribute("erreur"); int stock = entier(p.get("stock")); %>
<main><h1>Passer une commande</h1>
<% if (erreur != null) { %><div class="error"><%= esc(erreur) %></div><% } %>
<section class="detail"><h2><%= esc(p.get("nom")) %></h2><p>Prix unitaire : <strong><%= montant(p.get("prix")) %> TND</strong></p><p>Stock : <%= stock %></p>
<form action="<%= ctx %>/commande" method="post"><input type="hidden" name="produitId" value="<%= entier(p.get("id")) %>">
<label for="nom">Nom complet</label><input id="nom" name="nom" required maxlength="120" value="<%= esc(request.getParameter("nom")) %>">
<label for="email">E-mail</label><input id="email" name="email" type="email" required maxlength="180" value="<%= esc(request.getParameter("email")) %>">
<label for="quantite">Quantité</label><input id="quantite" name="quantite" type="number" min="1" max="<%= Math.max(stock, 1) %>" value="1" required>
<button type="submit" <%= stock > 0 ? "" : "disabled" %>>Confirmer la commande</button></form></section>
</main><footer>UniShop v4 — api-gateway · catalogue-service · commande-service · notification-service</footer></body></html>
