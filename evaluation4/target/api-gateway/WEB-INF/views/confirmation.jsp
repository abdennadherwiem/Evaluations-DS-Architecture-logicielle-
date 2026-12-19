<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %><!DOCTYPE html><html lang="fr"><head><meta charset="UTF-8"><title>UniShop v4 - Confirmation</title><link rel="stylesheet" href="<%= request.getContextPath() %>/assets/style.css"></head><body><%@ include file="_entete.jspf" %>
<% Map<String, Object> r = (Map<String, Object>) request.getAttribute("resultat");
   Map<String, Object> c = (Map<String, Object>) r.get("commande"); Map<String, Object> client = (Map<String, Object>) c.get("client");
   Map<String, Object> resa = (Map<String, Object>) r.get("reservation"); Map<String, Object> notif = (Map<String, Object>) r.get("notification"); %>
<main><section class="detail"><h1>Commande enregistrée</h1>
<p>Merci <strong><%= esc(client.get("nom")) %></strong>, votre commande a été enregistrée.</p>
<p>Numéro de commande : <strong>#<%= entier(c.get("id")) %></strong></p>
<% for (Map<String, Object> l : (List<Map<String, Object>>) c.get("lignes")) { %><p><%= esc(l.get("produitNom")) %> × <%= entier(l.get("quantite")) %> = <%= montant(l.get("sousTotal")) %> TND</p><% } %>
<p class="price">Total : <%= montant(c.get("montantTotal")) %> TND</p>
<p>Réservation de stock n° <%= entier(resa.get("id")) %> : <strong><%= esc(resa.get("statut")) %></strong> (catalogue-service)</p>
<% if (Boolean.TRUE.equals(notif.get("envoyee"))) { %><p style="color:#0a7d33"><strong>&#9993; Confirmation envoyée (notification-service).</strong></p>
<% } else { %><p class="warn"><strong><%= esc(notif.get("message")) %></strong></p><% } %>
<a class="button" href="<%= ctx %>/produits">Retour au catalogue</a></section></main><footer>UniShop v4 — api-gateway · catalogue-service · commande-service · notification-service</footer></body></html>
