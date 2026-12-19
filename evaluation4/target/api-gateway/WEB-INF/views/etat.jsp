<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %><!DOCTYPE html><html lang="fr"><head><meta charset="UTF-8"><title>UniShop v4 - État des services</title><link rel="stylesheet" href="<%= request.getContextPath() %>/assets/style.css"></head><body><%@ include file="_entete.jspf" %>
<% Map<String, Map<String, Object>> etats = (Map<String, Map<String, Object>>) request.getAttribute("etats"); Map<String, String> routes = (Map<String, String>) request.getAttribute("routes"); %>
<main><h1>État de l'architecture microservices</h1>
<table class="services"><tr><th>Microservice</th><th>Adresse</th><th>État</th><th>Détail (GET /api/health)</th><th>Temps</th></tr>
<% for (Map.Entry<String, Map<String, Object>> e : etats.entrySet()) { Map<String, Object> s = e.getValue(); boolean up = "UP".equals(s.get("status"));
   Map<String, Object> d = s.get("detail") instanceof Map ? (Map<String, Object>) s.get("detail") : null; %>
<tr><td><strong><%= esc(e.getKey()) %></strong></td><td><code><%= esc(s.get("url")) %></code></td><td class="<%= up ? "up" : "down" %>"><%= up ? "● UP" : "● DOWN" %></td>
<td><% if (d != null) { %><%= esc(d.get("domaine")) %><% if (d.get("base") != null) { %><br><%= esc(d.get("base")) %><% } %><% if (d.get("canal") != null) { %><br>canal : <%= esc(d.get("canal")) %>, envois : <%= entier(d.get("envois")) %><% } %><% if (d.get("dependances") instanceof Map) { %><br>dépendances : <% for (Map.Entry<String, Object> dep : ((Map<String, Object>) d.get("dependances")).entrySet()) { %><%= esc(dep.getKey()) %> <span class="<%= "UP".equals(dep.getValue()) ? "up" : "down" %>"><%= esc(dep.getValue()) %></span> &nbsp;<% } %><% } %><% } else { %><%= esc(s.get("erreur")) %><% } %></td>
<td><%= s.get("ms") %> ms</td></tr><% } %></table>
<h2>Table de routage de l'api-gateway</h2>
<table class="services"><tr><th>Chemin public</th><th>Microservice cible</th></tr>
<% for (Map.Entry<String, String> r : routes.entrySet()) { %><tr><td><code><%= esc(r.getKey()) %></code></td><td><%= esc(r.getValue()) %></td></tr><% } %>
<tr><td><code>/api/health</code></td><td>api-gateway (agrégation de l'état des 3 services)</td></tr></table>
</main><footer>UniShop v4 — api-gateway · catalogue-service · commande-service · notification-service</footer></body></html>
