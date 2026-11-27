package com.ejemplo.derosoft.service;

import com.ejemplo.derosoft.persistence.repository.PortalReadRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Service
public class PortalViewService {
    private final PortalReadRepository reads;

    public PortalViewService(PortalReadRepository reads) {
        this.reads = reads;
    }

    public int pendingOrderCount() {
        return reads.pendingOrderCount();
    }

    public int productionOrderCount() {
        return reads.productionOrderCount();
    }

    public int finishedOrderCount() {
        return reads.finishedOrderCount();
    }

    public int lowStockMaterialCount() {
        return reads.lowStockMaterialCount();
    }

    public List<Map<String, Object>> dashboardOrders() {
        return reads.dashboardOrders();
    }

    public List<Map<String, Object>> orderVariants() {
        return reads.orderVariants();
    }

    public Map<String, Object> selectedVariant(int id) {
        return reads.selectedVariant(id);
    }

    public List<Map<String, Object>> recipeForCalculation(int id) {
        return reads.recipeForCalculation(id);
    }

    public List<Map<String, Object>> materialsWithProviders() {
        return reads.materialsWithProviders();
    }

    public List<Map<String, Object>> providersByName() {
        return reads.providersByName();
    }

    public Map<String, Object> materialById(int id) {
        return reads.materialById(id);
    }

    public List<Map<String, Object>> inventoryMovements() {
        return reads.inventoryMovements();
    }

    public List<Map<String, Object>> clientsById() {
        return reads.clientsById();
    }

    public List<Map<String, Object>> providersById() {
        return reads.providersById();
    }

    public Map<String, Object> clientById(int id) {
        return reads.clientById(id);
    }

    public Map<String, Object> providerById(int id) {
        return reads.providerById(id);
    }

    public List<Map<String, Object>> productsByName() {
        return reads.productsByName();
    }

    public List<Map<String, Object>> materialsByName() {
        return reads.materialsByName();
    }

    public List<Map<String, Object>> variantsWithStock() {
        return reads.variantsWithStock();
    }

    public List<Map<String, Object>> allRecipes() {
        return reads.allRecipes();
    }

    public Map<String, Object> variantForEdit(int id) {
        return reads.variantForEdit(id);
    }

    public List<Map<String, Object>> recipesForEdit(int id) {
        return reads.recipesForEdit(id);
    }

    public List<Map<String, Object>> ordersForRemission() {
        return reads.ordersForRemission();
    }

    public List<Map<String, Object>> satellitesByName() {
        return reads.satellitesByName();
    }

    public Map<String, Object> satelliteById(int id) {
        return reads.satelliteById(id);
    }

    public Map<String, Object> productById(int id) {
        return reads.productById(id);
    }

    public Map<String, Object> orderDetails(int id) {
        return reads.orderDetails(id);
    }

    public Map<String, Object> orderDetailsByCode(String code) {
        return reads.orderDetailsByCode(code);
    }

    public List<Map<String, Object>> remissionMaterials(int id) {
        return reads.remissionMaterials(id);
    }

    public List<Map<String, Object>> clientsByCompany() {
        return reads.clientsByCompany();
    }

    public List<Map<String, Object>> variantsForDispatch() {
        return reads.variantsForDispatch();
    }

    public List<Map<String, Object>> dispatchDetails() {
        return reads.dispatchDetails();
    }

    public List<Map<String, Object>> dispatchDetailsById(int id) {
        return reads.dispatchDetailsById(id);
    }

    public Map<String, Object> variantStock(int id) {
        return reads.variantStock(id);
    }

    public List<Map<String, Object>> usersById() {
        return reads.usersById();
    }

    public Map<String, Object> userById(int id) {
        return reads.userById(id);
    }
}
