<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" import="tn.unishop.model.*, java.util.List" %><%@ page import="static tn.unishop.web.Html.esc" %><% String ctx = request.getContextPath(); %>
<!DOCTYPE html><html lang="fr"><head><meta charset="UTF-8"><title>UniShop - Confirmation</title><link rel="stylesheet" href="<%= ctx %>/assets/style.css"></head><body>
<header><a class="brand" href="<%= ctx %>/produits">UniShop</a><nav><a href="<%= ctx %>/produits">Catalogue</a><a href="<%= ctx %>/api/produits">API REST</a></nav></header>
<% ResultatCommande r = (ResultatCommande) request.getAttribute("resultat"); Commande c = r.getCommande(); %>
<main><section class="detail"><h1>Commande enregistrée</h1>
<p>Merci <strong><%= esc(c.getClient().getNom()) %></strong>, votre commande a été enregistrée.</p>
<p>Numéro de commande : <strong>#<%= c.getId() %></strong></p>
<% for (LigneCommande l : c.getLignes()) { %><p><%= esc(l.getProduitNom()) %> × <%= l.getQuantite() %> = <%= esc(l.getSousTotal()) %> TND</p><% } %>
<p class="price">Total : <%= esc(c.getMontantTotal()) %> TND</p>
<p>Le stock a été mis à jour.</p>
<% if (r.isNotificationEnvoyee()) { %><p style="color:#0a7d33"><strong>&#9993; Confirmation envoyée.</strong></p>
<% } else { %><p style="color:#b45309"><strong>La commande est bien enregistrée, mais la confirmation n'a pas pu être envoyée.</strong></p><% } %>
<a class="button" href="<%= ctx %>/produits">Retour au catalogue</a></section></main></body></html>
