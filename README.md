# Smooth Fade

A client mod for Minecraft Beta 1.7.3. It fades block light over a few ticks.


## Controls

Video Settings:

- `Smooth Fade: ON/OFF`
- `Fade Step: N/tick` sets how far the light moves each tick, from 1 to 4
  levels in half steps. The default is 1.5.


## Limits

- A step is drawn as one jump per tick, so two sections can show different
  light in the same frame.
- A fade whose cells are all more than 48 blocks from the camera settles at
  once.
- The write budget counts each cell's last step, so a cell whose step grows can
  go over it.