package com.example.demo.restaurant;

import com.example.demo.restaurant.model.AddOrderItemRequest;
import com.example.demo.restaurant.model.BusinessOverview;
import com.example.demo.restaurant.model.CreateMemberRechargeRequest;
import com.example.demo.restaurant.model.CreateMemberRequest;
import com.example.demo.restaurant.model.MemberLibrary;
import com.example.demo.restaurant.model.MemberLibraryItem;
import com.example.demo.restaurant.model.CreateMenuItemRequest;
import com.example.demo.restaurant.model.CreatePaymentRequest;
import com.example.demo.restaurant.model.CreateTableRequest;
import com.example.demo.restaurant.model.UpdateMenuItemRequest;
import com.example.demo.restaurant.model.DiningOrder;
import com.example.demo.restaurant.model.PaymentRecord;
import com.example.demo.restaurant.model.RestaurantDashboard;
import com.example.demo.restaurant.model.RestaurantMember;
import com.example.demo.restaurant.model.UpdateTableGuestsRequest;
import java.time.LocalDate;
import java.util.List;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
public class RestaurantController {

    private final RestaurantService restaurantService;

    public RestaurantController(RestaurantService restaurantService) {
        this.restaurantService = restaurantService;
    }

    @GetMapping("/api/restaurant/dashboard")
    public RestaurantDashboard dashboard(@RequestParam(required = false) Long tableId) {
        return restaurantService.dashboard(tableId);
    }

    @GetMapping("/api/restaurant/overview")
    public BusinessOverview overview(
            @RequestParam(required = false) LocalDate start,
            @RequestParam(required = false) LocalDate end
    ) {
        return restaurantService.overview(start, end);
    }

    @GetMapping("/api/restaurant/payments")
    public List<PaymentRecord> payments() {
        return restaurantService.payments();
    }

    @PostMapping("/api/restaurant/payments")
    public PaymentRecord createPayment(@RequestBody CreatePaymentRequest request) {
        return restaurantService.payCurrentOrder(request);
    }

    @GetMapping("/api/restaurant/members")
    public List<RestaurantMember> members() {
        return restaurantService.members();
    }

    @GetMapping("/api/restaurant/members/by-phone")
    public RestaurantMember memberByPhone(@RequestParam String phone) {
        return restaurantService.findMemberByPhone(phone);
    }

    @GetMapping("/api/restaurant/members/library")
    public MemberLibrary memberLibrary() {
        return restaurantService.memberLibrary();
    }

    @PostMapping("/api/restaurant/members")
    public RestaurantMember createMember(@RequestBody CreateMemberRequest request) {
        return restaurantService.createMember(request);
    }

    @PostMapping("/api/restaurant/members/recharge")
    public MemberLibraryItem rechargeMember(@RequestBody CreateMemberRechargeRequest request) {
        return restaurantService.rechargeMember(request);
    }

    @PostMapping("/api/restaurant/tables")
    public RestaurantDashboard createTable(@RequestBody CreateTableRequest request) {
        return restaurantService.createTable(request);
    }

    @PutMapping("/api/restaurant/tables/{tableId}/guests")
    public RestaurantDashboard updateTableGuests(
            @PathVariable long tableId,
            @RequestBody UpdateTableGuestsRequest request
    ) {
        return restaurantService.updateTableGuests(tableId, request.guestCount());
    }

    @PostMapping("/api/restaurant/menu-items")
    public RestaurantDashboard createMenuItem(
            @RequestBody CreateMenuItemRequest request,
            @RequestParam(required = false) Long tableId
    ) {
        return restaurantService.createMenuItem(request, tableId);
    }

    @DeleteMapping("/api/restaurant/tables/{tableId}")
    public RestaurantDashboard deleteTable(@PathVariable long tableId) {
        return restaurantService.deleteTable(tableId);
    }

    @PutMapping("/api/restaurant/menu-items/{itemId}")
    public RestaurantDashboard updateMenuItem(
            @PathVariable long itemId,
            @RequestBody UpdateMenuItemRequest request,
            @RequestParam(required = false) Long tableId
    ) {
        return restaurantService.updateMenuItem(itemId, request, tableId);
    }

    @DeleteMapping("/api/restaurant/menu-items/{itemId}")
    public RestaurantDashboard deleteMenuItem(
            @PathVariable long itemId,
            @RequestParam(required = false) Long tableId
    ) {
        return restaurantService.deleteMenuItem(itemId, tableId);
    }

    @PostMapping("/api/restaurant/menu-items/{itemId}/image")
    public RestaurantDashboard uploadDishImage(
            @PathVariable long itemId,
            @RequestParam("file") MultipartFile file,
            @RequestParam(required = false) Long tableId
    ) {
        return restaurantService.uploadDishImage(itemId, file, tableId);
    }

    @PostMapping("/api/restaurant/order-items")
    public DiningOrder addItem(@RequestBody AddOrderItemRequest request) {
        return restaurantService.addItem(request);
    }

    @DeleteMapping("/api/restaurant/tables/{tableId}/order-items/{lineId}")
    public DiningOrder deleteLine(@PathVariable long tableId, @PathVariable long lineId) {
        return restaurantService.deleteLine(tableId, lineId);
    }

    @PostMapping("/api/restaurant/tables/{tableId}/clear")
    public DiningOrder clearTable(@PathVariable long tableId) {
        return restaurantService.clearTable(tableId);
    }
}
