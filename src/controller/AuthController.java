
package controller;

import auth.CustomerPinService;

public class AuthController {

    private final CustomerPinService customerPinService;

    public AuthController() {
        this.customerPinService = new CustomerPinService();
    }

}
