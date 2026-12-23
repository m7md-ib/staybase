package com.staybase.room;

import static java.util.stream.Collectors.counting;
import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.toList;

import java.util.List;
import java.util.TreeMap;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/** Reception's key rack: every room and its state now, floor by floor. */
@Controller
public class RoomBoardController {

    private final RoomService rooms;

    public RoomBoardController(RoomService rooms) {
        this.rooms = rooms;
    }

    @GetMapping("/desk")
    public String board(Model model) {
        List<Room> all = rooms.rooms();
        model.addAttribute("floors", all.stream().collect(groupingBy(Room::getFloor, TreeMap::new, toList())));
        model.addAttribute("counts", all.stream().collect(groupingBy(Room::getStatus, counting())));
        model.addAttribute("statuses", RoomStatus.values());
        return "desk/home";
    }
}
