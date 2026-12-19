<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" import="tn.unishop.model.*, java.util.List" %><%@ page import="static tn.unishop.web.Html.esc" %><% String ctx = request.getContextPath(); %>
<!DOCTYPE html><html lang="fr"><head><meta charset="UTF-8"><title>UniShop - Commander</title><link rel="stylesheet" href="<%= ctx %>/assets/style.css"></head><body>
<header><a class="brand" href="<%= ctx %>/produits">UniShop</a><nav><a href="<%= ctx %>/produits">Catalogue</a><a href="<%= ctx %>/api/produits">API REST</a></nav></header>
<% Produit produit = (Produit) request.getAttribute("produit"); String erreur = (String) request.getAttribute("erreur"); %>
<main><h1>Passer une commande</h1>
<% if (erreur != null) { %><div class="error"><%= esc(erreur) %></div><% } %>
<section class="detail"><h2><%= esc(produit.getNom()) %></h2><p>Prix unitaire : <strong><%= esc(produit.getPrix()) %> TND</strong></p><p>Stock : <%= produit.getStock() %></p>
<form action="<%= ctx %>/commande" method="post"><input type="hidden" name="produitId" value="<%= produit.getId() %>">
<label for="nom">Nom complet</label><input id="nom" name="nom" required maxlength="120" value="<%= esc(request.getParameter("nom")) %>">
<label for="email">E-mail</label><input id="email" name="email" type="email" required maxlength="180" value="<%= esc(request.getParameter("email")) %>">
<label for="quantite">Quantité</label><input id="quantite" name="quantite" type="number" min="1" max="<%= produit.getStock() %>" value="1" required>
<button type="submit" <%= produit.estDisponible() ? "" : "disabled" %>>Confirmer la commande</button></form></section>
</main></body></html>
