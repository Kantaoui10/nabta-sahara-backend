
package ma.nabta.sahara.controller;

import jakarta.validation.Valid;

import ma.nabta.sahara.dto.irrigation.IrrigationEstimationRequest;
import ma.nabta.sahara.dto.irrigation.IrrigationEstimationResponse;
import ma.nabta.sahara.service.IrrigationEstimationService;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/irrigation")
public class IrrigationEstimationController {

    private final IrrigationEstimationService estimationService;

    public IrrigationEstimationController(
            IrrigationEstimationService estimationService) {
        this.estimationService = estimationService;
    }

    @PostMapping("/estimate")
    public IrrigationEstimationResponse estimate(
            @Valid @RequestBody IrrigationEstimationRequest request) {
        return estimationService.estimate(request);
    }
}
