<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" import="tn.unishop.model.*, java.util.List" %><%@ page import="static tn.unishop.web.Html.esc" %><% String ctx = request.getContextPath(); %>
<!DOCTYPE html><html lang="fr"><head><meta charset="UTF-8"><title>UniShop - Détail produit</title><link rel="stylesheet" href="<%= ctx %>/assets/style.css"></head><body>
<header><a class="brand" href="<%= ctx %>/produits">UniShop</a><nav><a href="<%= ctx %>/produits">Catalogue</a><a href="<%= ctx %>/api/produits">API REST</a></nav></header>
<% Produit produit = (Produit) request.getAttribute("produit"); %>
<main><a href="<%= ctx %>/produits">← Retour au catalogue</a>
<section class="detail"><span class="category"><%= esc(produit.getCategorie()) %></span><h1><%= esc(produit.getNom()) %></h1>
<p><%= esc(produit.getDescription()) %></p><p class="price"><%= esc(produit.getPrix()) %> TND</p><p>Stock disponible : <%= produit.getStock() %></p>
<% if (produit.estDisponible()) { %><a class="button" href="<%= ctx %>/commande?id=<%= produit.getId() %>">Commander</a><% } else { %><p>Produit indisponible.</p><% } %>
</section></main></body></html>
