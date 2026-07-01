import { Component, inject, OnInit } from '@angular/core';

import { CommonModule } from '@angular/common';
import { PingService } from '../../services/ping-service';

@Component({
  selector: 'app-home',
  standalone: true,
  imports: [CommonModule],
  templateUrl: './home.html',
  styleUrl: './home.css',
})
export class Home {
  private pong = inject(PingService);
  ping$ = this.pong.getPong();
}
