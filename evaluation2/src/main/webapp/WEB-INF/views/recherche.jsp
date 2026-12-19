<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" import="tn.unishop.model.*, java.util.List" %><%@ page import="static tn.unishop.web.Html.esc" %><% String ctx = request.getContextPath(); %>
<!DOCTYPE html><html lang="fr"><head><meta charset="UTF-8"><title>UniShop - Recherche</title><link rel="stylesheet" href="<%= ctx %>/assets/style.css"></head><body>
<header><a class="brand" href="<%= ctx %>/produits">UniShop</a><nav><a href="<%= ctx %>/produits">Catalogue</a><a href="<%= ctx %>/api/produits">API REST</a></nav></header>
<% String terme = (String) request.getAttribute("terme"); List<Produit> produits = (List<Produit>) request.getAttribute("produits"); %>
<main><h1>Résultats de recherche</h1>
<form class="search" action="<%= ctx %>/recherche" method="get"><label for="q">Nom ou catégorie</label><input id="q" name="q" value="<%= esc(terme) %>" placeholder="Rechercher"><button type="submit">Rechercher</button></form>
<p>Résultats pour : <strong><%= esc(terme) %></strong></p>
<div class="products"><% for (Produit p : produits) { %><article class="product"><span class="category"><%= esc(p.getCategorie()) %></span><h2><%= esc(p.getNom()) %></h2><p><%= esc(p.getDescription()) %></p><p class="price"><%= esc(p.getPrix()) %> TND</p><p>Stock : <%= p.getStock() %></p><a class="button" href="<%= ctx %>/produit?id=<%= p.getId() %>">Voir le produit</a></article><% } %></div>
<% if (produits.isEmpty()) { %><p>Aucun résultat.</p><% } %>
</main></body></html>
