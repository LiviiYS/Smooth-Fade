package smoothfade.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.src.Block;
import net.minecraft.src.IBlockAccess;
import net.minecraft.src.RenderBlocks;
import net.minecraft.src.Tessellator;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import smoothfade.light.FadeSetting;
import smoothfade.fluid.FluidFace;

@Mixin(RenderBlocks.class)
public class RenderBlocksFluidFadeMixin {

    @Shadow
    private IBlockAccess blockAccess;

    @Unique
    private final double[] smoothfade$vertexX = new double[4];

    @Unique
    private final double[] smoothfade$vertexY = new double[4];

    @Unique
    private final double[] smoothfade$vertexZ = new double[4];

    @Unique
    private final double[] smoothfade$textureU = new double[4];

    @Unique
    private final double[] smoothfade$textureV = new double[4];

    @Unique
    private final FluidFace.Sample smoothfade$sample = new FluidFace.Sample();

    @Unique
    private Block smoothfade$fluid;

    @Unique
    private int smoothfade$blockX;

    @Unique
    private int smoothfade$blockY;

    @Unique
    private int smoothfade$blockZ;

    @Unique
    private int smoothfade$vertexCount;

    @Unique
    private float smoothfade$red;

    @Unique
    private float smoothfade$green;

    @Unique
    private float smoothfade$blue;

    @Unique
    private final float[] smoothfade$quadLight = new float[4];

    @Unique
    private boolean smoothfade$smoothing;

    @Unique
    private boolean smoothfade$full;

    @Unique
    private boolean smoothfade$submerged;

    @Unique
    private final FluidFace.Occluders smoothfade$occluders = new FluidFace.Occluders();

    @Unique
    private final int[] smoothfade$cells = new int[FluidFace.COVER_CELLS];

    @Unique
    private boolean smoothfade$sampled;

    @Inject(method = "renderBlockFluids", at = @At("HEAD"), cancellable = true, require = 1)
    private void smoothfade$beginFluid(Block block, int x, int y, int z,
            CallbackInfoReturnable<Boolean> info) {
        this.smoothfade$smoothing = FadeSetting.enabled() && Minecraft.isAmbientOcclusionEnabled();
        this.smoothfade$vertexCount = 0;
        if (this.smoothfade$smoothing && this.smoothfade$skipInteriorWater(block, x, y, z)) {
            info.setReturnValue(Boolean.FALSE);
            return;
        }
        if (this.smoothfade$smoothing) {
            this.smoothfade$fluid = block;
            this.smoothfade$blockX = x;
            this.smoothfade$blockY = y;
            this.smoothfade$blockZ = z;
            this.smoothfade$sampled = false;
            this.smoothfade$full = FluidFace.isFull(
                    this.blockAccess.getLightBrightness(x, y, z));
            this.smoothfade$submerged = FluidFace.isWater(
                    this.blockAccess.getBlockId(x, y + 1, z));
            this.smoothfade$occluders.begin();
            int color = block.colorMultiplier(this.blockAccess, x, y, z);
            this.smoothfade$red = (color >> 16 & 0xFF) / 255.0F;
            this.smoothfade$green = (color >> 8 & 0xFF) / 255.0F;
            this.smoothfade$blue = (color & 0xFF) / 255.0F;
        }
    }

    @Redirect(method = "renderBlockFluids", require = 1,
            at = @At(value = "INVOKE", target = "Lnw;a(DDDDD)V", remap = false))
    private void smoothfade$fluidVertex(Tessellator tessellator, double x, double y, double z,
            double u, double v) {
        if (!this.smoothfade$smoothing) {
            tessellator.addVertexWithUV(x, y, z, u, v);
            return;
        }
        int slot = this.smoothfade$vertexCount++;
        this.smoothfade$vertexX[slot] = x;
        this.smoothfade$vertexY[slot] = y;
        this.smoothfade$vertexZ[slot] = z;
        this.smoothfade$textureU[slot] = u;
        this.smoothfade$textureV[slot] = v;
        if (this.smoothfade$vertexCount == 4) {
            this.smoothfade$flush(tessellator);
        }
    }

    @Inject(method = "renderBlockFluids", at = @At("RETURN"), require = 1)
    private void smoothfade$finishFluid(Block block, int x, int y, int z,
            CallbackInfoReturnable<Boolean> info) {
        int count = this.smoothfade$vertexCount;
        this.smoothfade$vertexCount = 0;
        for (int i = 0; i < count; i++) {
            Tessellator.instance.addVertexWithUV(this.smoothfade$vertexX[i],
                    this.smoothfade$vertexY[i], this.smoothfade$vertexZ[i],
                    this.smoothfade$textureU[i], this.smoothfade$textureV[i]);
        }
    }

    @Unique
    private void smoothfade$flush(Tessellator tessellator) {
        this.smoothfade$vertexCount = 0;
        int face = FluidFace.face(this.smoothfade$vertexX, this.smoothfade$vertexY,
                this.smoothfade$vertexZ, this.smoothfade$blockX, this.smoothfade$blockY,
                this.smoothfade$blockZ);
        if (face == FluidFace.TOP && FluidFace.topHidden(this.blockAccess, this.smoothfade$blockX,
                this.smoothfade$blockY, this.smoothfade$blockZ, this.smoothfade$cells)) {
            return;
        }
        float shade = FluidFace.shade(face);
        for (int i = 0; i < 4; i++) {
            int cornerX = FluidFace.cornerX(this.smoothfade$vertexX[i], this.smoothfade$blockX);
            int cornerZ = FluidFace.cornerZ(this.smoothfade$vertexZ[i], this.smoothfade$blockZ);
            this.smoothfade$quadLight[i] = this.smoothfade$vertexLight(face, cornerX, cornerZ,
                    this.smoothfade$vertexY[i]);
        }
        int shift = FluidFace.diagonalShift(this.smoothfade$quadLight);
        for (int slot = 0; slot < 4; slot++) {
            int i = (slot + shift) & 3;
            float light = this.smoothfade$quadLight[i];
            tessellator.setColorOpaque_F(this.smoothfade$red * shade * light,
                    this.smoothfade$green * shade * light, this.smoothfade$blue * shade * light);
            tessellator.addVertexWithUV(this.smoothfade$vertexX[i], this.smoothfade$vertexY[i],
                    this.smoothfade$vertexZ[i], this.smoothfade$textureU[i], this.smoothfade$textureV[i]);
        }
    }

    @Unique
    private float smoothfade$vertexLight(int face, int cornerX, int cornerZ, double vertexY) {
        if (this.smoothfade$full) {
            return 1.0F;
        }
        if (face == FluidFace.TOP) {
            this.smoothfade$sampleAll();
            return FluidFace.corner(this.smoothfade$sample.block, cornerX, cornerZ)
                    * this.smoothfade$topOccluder(cornerX, cornerZ, vertexY);
        }
        if (face == FluidFace.BOTTOM) {
            this.smoothfade$sampleAll();
            return FluidFace.corner(this.smoothfade$sample.below, cornerX, cornerZ)
                    * FluidFace.BASE_CAP;
        }
        return this.smoothfade$sideLight(face, cornerX, cornerZ, vertexY);
    }

    @Unique
    private float smoothfade$topOccluder(int cornerX, int cornerZ, double vertexY) {
        int x = this.smoothfade$blockX;
        int y = this.smoothfade$blockY + 1;
        int z = this.smoothfade$blockZ;
        int ax = cornerX == 0 ? x - 1 : x + 1;
        int az = cornerZ == 0 ? z - 1 : z + 1;
        return FluidFace.occluder(this.smoothfade$isOpaque(x, y, z),
                this.smoothfade$isOpaque(ax, y, z),
                this.smoothfade$isOpaque(x, y, az),
                this.smoothfade$isOpaque(ax, y, az),
                FluidFace.capFactor(FluidFace.cornerY(vertexY, this.smoothfade$blockY)));
    }

    @Unique
    private float smoothfade$sideLight(int face, int cornerX, int cornerZ, double vertexY) {
        this.smoothfade$sampleAll();
        float height = FluidFace.cornerY(vertexY, this.smoothfade$blockY);
        float below = FluidFace.corner(this.smoothfade$sample.below, cornerX, cornerZ);
        float atLevel = FluidFace.corner(this.smoothfade$sample.block, cornerX, cornerZ);
        float above = FluidFace.corner(this.smoothfade$sample.above, cornerX, cornerZ);
        float base = FluidFace.sideCorner(below, atLevel, above, height);
        float ao = this.smoothfade$occluderFactor(face, cornerX, cornerZ, height);
        return base * ao;
    }

    @Unique
    private void smoothfade$sampleAll() {
        if (this.smoothfade$sampled) {
            return;
        }
        FluidFace.sample(this.smoothfade$fluid, this.blockAccess, this.smoothfade$blockX,
                this.smoothfade$blockY, this.smoothfade$blockZ, this.smoothfade$sample);
        if (this.smoothfade$submerged) {
            FluidFace.dimWater(this.smoothfade$sample.below.light);
            FluidFace.dimWater(this.smoothfade$sample.above.light);
        }
        this.smoothfade$sampled = true;
    }

    @Unique
    private float smoothfade$occluderFactor(int face, int cornerX, int cornerZ, float height) {
        int x = this.smoothfade$blockX;
        int y = this.smoothfade$blockY;
        int z = this.smoothfade$blockZ;
        int up = height >= 0.5F ? 1 : 0;
        boolean alongX = face == FluidFace.WEST || face == FluidFace.EAST;
        int nx = alongX ? (face == FluidFace.WEST ? -1 : 1) : 0;
        int nz = alongX ? 0 : (face == FluidFace.NORTH ? -1 : 1);
        int tx = alongX ? 0 : (cornerX == 0 ? -1 : 1);
        int tz = alongX ? (cornerZ == 0 ? -1 : 1) : 0;
        boolean direct = this.smoothfade$isOpaque(x + nx, y, z + nz);
        boolean sideH = this.smoothfade$isOpaque(x + nx + tx, y, z + nz + tz);
        boolean sideV = this.smoothfade$isOpaque(x + nx, y + up, z + nz);
        boolean diagonal = this.smoothfade$isOpaque(x + nx + tx, y + up, z + nz + tz);
        return FluidFace.occluder(direct, sideH, sideV, diagonal);
    }

    @Unique
    private boolean smoothfade$isOpaque(int x, int y, int z) {
        return this.smoothfade$occluders.at(this.blockAccess, this.smoothfade$blockX,
                this.smoothfade$blockY, this.smoothfade$blockZ, x, y, z);
    }

    @Unique
    private boolean smoothfade$skipInteriorWater(Block block, int x, int y, int z) {
        if (!FluidFace.isSourceWater(block.blockID)
                || this.blockAccess.getBlockMetadata(x, y, z) != 0) {
            return false;
        }
        return this.smoothfade$hides(x, y + 1, z)
                && this.smoothfade$hides(x, y, z - 1)
                && this.smoothfade$hides(x, y, z + 1)
                && this.smoothfade$hides(x - 1, y, z)
                && this.smoothfade$hides(x + 1, y, z)
                && this.smoothfade$hides(x, y - 1, z);
    }

    @Unique
    private boolean smoothfade$hides(int x, int y, int z) {
        return FluidFace.hides(this.blockAccess.getBlockId(x, y, z),
                this.blockAccess.getBlockMetadata(x, y, z));
    }
}
