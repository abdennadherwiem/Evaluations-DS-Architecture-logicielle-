<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %><!DOCTYPE html><html lang="fr"><head><meta charset="UTF-8"><title>UniShop v4 - Catalogue</title><link rel="stylesheet" href="<%= request.getContextPath() %>/assets/style.css"></head><body><%@ include file="_entete.jspf" %>
<% List<Map<String, Object>> produits = (List<Map<String, Object>>) request.getAttribute("produits"); %>
<main><h1>Catalogue des produits</h1>
<form class="search" action="<%= ctx %>/recherche" method="get"><label for="q">Rechercher un produit</label><input id="q" name="q" placeholder="Nom ou catégorie"><button type="submit">Rechercher</button></form>
<div class="products"><% for (Map<String, Object> p : produits) { %><article class="product"><span class="category"><%= esc(p.get("categorie")) %></span><h2><%= esc(p.get("nom")) %></h2><p><%= esc(p.get("description")) %></p><p class="price"><%= montant(p.get("prix")) %> TND</p><p>Stock : <%= entier(p.get("stock")) %></p><a class="button" href="<%= ctx %>/produit?id=<%= entier(p.get("id")) %>">Voir le produit</a></article><% } %></div>
<% if (produits.isEmpty()) { %><p>Aucun produit dans le catalogue.</p><% } %>
<p class="info">Données fournies par <strong>catalogue-service</strong> (base <code>catalogue_db</code>) via l'api-gateway.</p>
</main><footer>UniShop v4 — api-gateway · catalogue-service · commande-service · notification-service</footer></body></html>
